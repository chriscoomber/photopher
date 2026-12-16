# F01 Performance baseline: low-level design

> **Inputs.** F01 in `docs/04-features.md`; `docs/03-hld.md` (with step 4a's additions for F01);
> ADRs 0003, 0004, 0006, 0009, 0010, 0015, 0018, 0020, 0021; `docs/changes.md` (CHG-01, CHG-02);
> the code on `main` after F00. F01 cites no UX item, so nothing here comes from `docs/02-ux/`.
>
> **Readers.** The test author (who writes the unit tests first, `docs/process.md` §4) and the
> implementer. Every class a unit test targets has its signature here. Signatures are Kotlin unless
> a section says Java. Names in `code` are the names to use; private helpers are the implementer's.
> Section numbers in brackets inside the signature blocks' KDoc point into this LLD; they are not
> copied into code.

## Contents

1. Summary
2. Decisions (including F01's three deferred questions)
3. HLD sections the implementer reads
4. Modules, packages and build
5. Classes and interfaces
6. Behaviour
7. Persistence changes
8. UI
9. Threading and cancellation
10. Error cases
11. Unit and integration test list
12. Changes to existing code
13. Open questions
14. Notes for the architect (where this LLD settles or departs from the HLD's indicative text)
15. Clarity versus polish
16. Unproven until built: what the implementer tries first

---

## 1. Summary

F01 adds the parts that let the owner time a 10,000-photo library with the app's own code, in
both editions: C-Files' directory listing and reads (Windows FFM lister and a portable stub), the
first part of C-Scanner (walker, readers, processors, analyzers, batch writer, joined by bounded
channels), the CLIP image embedding run (worked out, not kept), the scan wiring in C-Root, the
generator of the large test library (C-PerfData), the timing harness (C-PerfReport) run through
a development-only 2-core launcher, and the source rule that keeps file opening inside C-Files.
It also fixes how the preview JPEG quality is chosen (the value itself is set at the F01 gate from
the measured run).

---

## 2. Decisions

### 2.1 F01's deferred questions

**Deferred question 1: limiting Photopher to 2 cores.**
- **Which cores.** Two physical cores of the machine's highest efficiency class (performance
  cores on a hybrid CPU; any cores on a non-hybrid CPU), each with all its logical processors
  (both hyper-threads where the core has them). When the top class has at least three cores, the
  first core of that class (the one Windows numbers lowest) is skipped, because Windows services
  more interrupts there. Only processor group 0 is used. Exact rule: 6.7.
- **How the run applies it.** From outside, as the HLD requires: a new development-only tool
  module `tools:two-cores` holds a small launcher program. It reads the processor topology
  (FFM), picks the cores, writes the target JVM's options into a Java argument file, and starts the
  target with `cmd /c start "" /b /wait /affinity <hex mask> <program> ...`, so the affinity is in
  force from process creation. It also passes `-XX:ActiveProcessorCount=<logical processors in the
  mask>` (the HLD's fallback, always used: it makes the JVM's sizing certain) and system properties
  naming the mask, which the harness reports. The harness separately reads its own process
  affinity (FFM) and prints a warning when the run is not limited (6.8.2). Neither the app nor the
  harness changes its own affinity.
- **How the owner starts the app limited (F02 to F04 checks).** Two Gradle tasks per edition and
  one for any program:
  - `.\gradlew :app-standard:runTwoCores` and `.\gradlew :app-ai:runTwoCores`: the edition from
    Gradle, with the installed app's JVM options, under the limit;
  - `.\gradlew :tools:two-cores:startLimited -PtwoCoresProgram="<path to Photopher.exe>"`: any
    program, for example the installed app's launcher, under the limit.

  `tools/two-cores/README.md` (new) documents the three commands, what the mask is and how to
  check it in Task Manager (Details, Set affinity). Step 5 folds it into the developer docs.

**Deferred question 2: links and reparse points in Windows tests** (applies to F02 criterion 7
too). Per case:

| Case | How it is tested |
|---|---|
| Every reparse-tag case (symbolic link, junction, cloud tags, any other tag, tag without the reparse bit) | **Unit tests of the entry rule on raw listing data** (`RawEntry`). This is the "fake that records reparse tags": it runs everywhere and covers the decision completely. |
| Directory junction | **Created for real** in the temp folder with `cmd /c mklink /J` (needs no rights). Always runs on Windows. |
| Symbolic link to a file, and to a folder | **Created for real** with `Files.createSymbolicLink`. Where Windows refuses (no Developer Mode, not administrator) the test is **skipped through a JUnit assumption** whose message is exactly: `symbolic links need Developer Mode or administrator rights on this machine`. |
| Non-link reparse-point file and folder (stand-ins for cloud entries kept locally) | **Listing created for real**: a test-only FFM helper sets a third-party (non-Microsoft) reparse tag on a temp file and a temp folder; the test asserts the parent's listing reports them as `FILE` and `DIRECTORY` with the right size and time. If Windows refuses to set the tag, the test is skipped with: `this machine does not allow setting a test reparse tag without administrator rights`. **Reading such a file and walking such a folder are not tested for real**: we assume (not checked; 16.5) that Windows cannot open an entry whose tag no installed filter handles, and the cloud filter that handles real cloud tags can't be driven by a test. Those two behaviours follow from the entry's kind and are covered by the pipeline's unit tests (a `FILE` entry is read, a `DIRECTORY` entry is walked). **Reading and walking real cloud-tagged entries therefore stays unproven through F01**; it is first checked by F02's real-folder owner check (HLD 7.5 item 4). F01's criterion 4 is met for the listing only on this point. If 16.5 shows Windows *can* open a test-tagged entry, the implementer adds the real read and walk tests instead. |
| "The listing does not open the file" | **For real**: the test opens the file exclusively (share mode 0, test-only FFM helper), then lists the folder and reads `attributes(path)`; both still give the right size and time, which they could not if they opened the file. At the pipeline level the recording fake `FileSystemPort` shows unchanged files are never read. |

**Deferred question 3: another JPEG decoding route (HQ-10).** Not mine to decide; it needs the
measured numbers. What F01 does now:
- the implementer first proves whether Skiko 0.156.1's documented codec API can decode a JPEG at
  a reduced scale (16.1), and records it in `PictureDecoder.SCALED_JPEG_OFFERED`;
- `perfReport` times full against scaled decoding at 12 MP and 48 MP whenever it is offered;
- as HLD 6.5 requires, C-Decoder uses scaled decoding only if it is offered **and** that check
  shows it faster: the implementer runs the harness's scaled-decoding step during step 4c (it
  compares two decodes on the same machine, so it needs neither the 2-core limit nor the library)
  and sets `PictureDecoder.SCALED_JPEG_IN_USE` to true only when scaled decoding is faster at both
  12 MP and 48 MP; the output goes in the implementer's report. The owner's gate run confirms it:
  the report flags a scaled route in use that measured slower (6.8.4);
- otherwise C-Decoder decodes at full size then scales;
- either way the report prints a "JPEG decoding route" section with those times and the projected
  first-scan cost per photo if the library were 48 MP, worded against the 144 ms target (6.8.4).

The owner decides at the F01 gate whether another route (for example libjpeg-turbo through FFM,
which needs an ADR) is wanted. This LLD adds no route. Returned as deferred (13).

### 2.2 Other decisions in this LLD's remit

1. **Walker reads stored fingerprints per folder**, not per scope (one catalog query and one
   preview query per folder that has candidate files), so memory stays flat with the library size.
2. **Which files the F01 walker takes**: names whose extension, ignoring case, is `jpg`, `jpeg`,
   `png`, `heic`, `heif` or `webp` (`SupportedFiles`). Everything else is passed by and counted.
   The format itself is still decided from the bytes. F02 may refine the list with its scan rules.
3. **Damaged and unreadable files get no row in F01** (skipped items arrive in F02). They are
   counted and, because they have no row, read again at every rescan; the report says so.
4. **Pipeline sizes**: 8 readers; processors = the app's CPU worker count; 2 queued files' bytes
   per processor; batches of 256; a part batch after 1 second; walker queue 4,096 items.
5. **`PhotoAnalyzer.analyze(picture)`** takes only the decoded picture and returns `Done` or
   `Failed`; nothing is kept until an embedding store exists. No photo ID is passed: analyzers run
   before the writer gives IDs.
6. **C-Decoder's path form (`decode(path, target)`) is not added in F01.** The harness's photo
   open reads through C-Files, reads the details, then decodes the bytes, which is what
   C-PhotoAccess will do; the path form arrives with the photo view.
7. **`TargetSize.FitWithin`** is added for the photo-open timing. The "typical view size" is a
   1920 × 1080 box (a maximised full-HD window).
8. **A screenful of previews is 100**: 120 px tiles (ADR 0006) in a maximised full-HD window give
   about 13 × 7.5; rounded up.
9. **1 KB = 1,000 bytes** in every budget comparison (19 KB = 19,000 bytes), the stricter reading.
10. **Report words against estimates**: an estimate is a range; "about x" means 0.75x to 1.25x;
    "under x" means 0 to x (6.8.3).
11. **Quality sweep**: qualities 70 to 95, on a deterministic sample of 1,000 manifest photos in
    the library's JPEG-to-HEIC proportion.
12. **Processors-alone samples**: the first 500 JPEG photos and the first 500 HEIC photos in
    manifest order (all of them if fewer).
13. **The rescan's mutation share is 1%.**
14. **Photo-open timing**: one cold decode, then the median of 5.
15. **Texture code lives in a new module `tools:photo-texture`** (Skiko only), used by the
    generator and by media's fixture maker (which makes the HEIC template). A separate module
    avoids a project dependency cycle between `media` and `tools:perf-dataset`.
16. **Manifest and marker formats**: a tab-separated manifest and a Java `Properties` marker, so
    no serialization library is added for a tool.
17. **`attributes(path)` on Windows uses `FindFirstFileExW` on the exact path** (no wildcard),
    not `GetFileAttributesExW`, because only the find data carries the reparse tag the entry rule
    needs. A drive root, which has no directory entry, falls back to `GetFileAttributesExW` and is
    always a directory (14).
18. **Gradle inputs for the performance tasks are project properties**: `-PperfTarget` (required),
    `-PperfCount` (default 10000), `-PperfSeed` (default 1), `-PperfMutate` (percent, generator
    only). The generator's own command line keeps the feature's syntax
    (`--count --target --seed --mutate`).
19. **`perfReport` generates or reuses the library first, unlimited**, through
    `generatePerfLibrary`, then the limited harness reuses it. Why: Gradle runs that task once,
    before both editions' runs, so the library is made once at full speed instead of on 2 cores
    inside the first edition's run. Generation is not timed (HLD 7.4); in the limited JVM only the
    restore of an earlier mutation runs.
20. **The preview quality and the scaled-JPEG switch are fixed by the implementer before the gate**
    (6.4), from an unlimited pre-check run; the owner's single `perfReport` run confirms them.
21. **Mutation is its own class** (`LibraryMutator`), separate from making and restoring
    libraries (`PerfLibraries`).

---

## 3. HLD sections the implementer reads

- 2.1 Modules (including "Tools and the shipped modules", "Source rules cover the tools too").
- 2.3 rows and texts: C-Scanner and "C-Scanner's pipeline"; C-Files and "How C-Files is built";
  C-OnlineOnlyProbe (for what F01 must *not* do yet); C-Decoder; C-Heif; C-ThumbMaker; C-ThumbStore;
  C-CatalogDb; C-Embedder; C-ClipModel; C-Root; C-PerfData; C-PerfReport; C-SourceRules.
- 2.4 Ports.
- 3.6 Schema changes before the first release (F01 changes no schema; read to know why).
- 4.15 A performance baseline run.
- 5 Threading and concurrency (all of it, including "Pipeline and back-pressure", "Which threads
  run what", "Limiting Photopher to 2 cores").
- 6.1 Errors; 6.5 Performance; 6.6 Disk use and previews; 6.12 Platforms ("Native libraries are
  never unpacked"); 6.13 Build, packaging and build checks.
- 7.2: the C-Files row, C-PerfData and C-PerfReport rows, "The file-opening rule", "C-Scanner unit
  tests: the pipeline".
- 7.4 "The generated large library", its life cycle, and "Where committed images come from".
- 7.6 Running the build locally.

---

## 4. Modules, packages and build

### 4.1 Where things go

| Module | New packages and files | Notes |
|---|---|---|
| `core` | `photopher.core.files` (listing values, `SupportedFiles`); `photopher.core.ports` (new `FileSystemPort`; additions to existing ports) | |
| `platform` | `photopher.platform.files` (C-Files), `photopher.platform.files.windows` (FFM lister, raw attributes) | Gains `coroutines-core`. Gains an `integrationTest` dependency on nothing new. |
| `data` | additions to `CatalogDb`, `ThumbStore`, the two `.sq` files (queries only) | |
| `media` | `photopher.media.decode` (scaled JPEG, fit-within, routes); `photopher.media.thumb` (render) | `fixtureMaker` source set gains `project(":tools:photo-texture")` and a `MakeHeicTemplate` entry |
| `services` | `photopher.services.scan` (the pipeline) | Gains `api(project(":core"))`, `coroutines-core`. |
| `ai` | `photopher.ai.clip` (preprocessing, embedding run) | |
| `app-shared` | `photopher.app` (`RootParts`, `ScanWiring`, `WorkerCounts`) | `services`, `media` and `platform` become `api` (the scan wiring's public types come from them). |
| `app-standard`, `app-ai` | new `perfReport` source set: `photopher.app.standard.perf`, `photopher.app.ai.perf` | Added by the edition convention plugin |
| `tools:photo-texture` (new) | `photopher.tools.texture` | Skiko only |
| `tools:perf-dataset` | `photopher.tools.perfdata` and sub-packages `plan`, `files`, `heic`, `guard` | Depends on `core`, `platform`, `tools:photo-texture`, Skiko, Apache Commons Imaging, `coroutines-core`; integration tests also on `media` and metadata-extractor. The HEIC template is a main resource: `tools/perf-dataset/src/main/resources/photopher/tools/perfdata/heic-template.heic`, with `SOURCES.md` beside it. |
| `tools:two-cores` (new) | `photopher.tools.twocores` | JDK only (FFM) |
| `tools:perf-report` (new) | `photopher.tools.perfreport` | Depends on `app-shared`, `core`, `data`, `media`, `services`, `platform`, `tools:perf-dataset`, `tools:two-cores`, `tools:photo-texture`, Skiko |
| `tools:source-rules` | new rule and coverage classes (Java) | |
| `build-logic` | `photopher.build`: `EditionJvmArgs`, `TwoCoreRunTask`, `PerfRunLock` (build service); the edition plugin gains the `perfReport` source set and tasks | |

`settings.gradle.kts` includes `:tools:photo-texture`, `:tools:two-cores`, `:tools:perf-report`.
The root `check` already depends on every leaf project's `check`.

**Apache Commons Imaging** (ADR 0018, Apache-2.0) joins `gradle/libs.versions.toml` as a
dependency of `tools:perf-dataset` only. The implementer pins one exact version there (no ranges,
no dynamic versions): its latest release, which may be on an alpha (`1.0.0-alphaN`) line. ADR 0018
already allows the library for this module, so no new ADR is needed. Its exact API is unproven
until built (16.8).

### 4.2 Gradle tasks

| Task | Type and behaviour |
|---|---|
| `:tools:perf-dataset:generatePerfLibrary` | `JavaExec`, not limited. Passes `--target <perfTarget> --count <perfCount> --seed <perfSeed>` and, when `perfMutate` is set, `--mutate <perfMutate>`; system property `photopher.repoRoot` = the repository root. Fails with a clear message when `perfTarget` is missing. |
| `:app-standard:perfReport`, `:app-ai:perfReport` | `TwoCoreRunTask` (build-logic). Depends on `generatePerfLibrary` (same properties, no mutate), `prepareEndToEndResources`, `prepareEndToEndSkiko`. Starts the two-cores launcher in Java mode; the target JVM runs `photopher.app.<edition>.perf.PerfReportMainKt` with the `perfReport` source set's runtime classpath, the edition's JVM options from `EditionJvmArgs`, and system properties `compose.application.resources.dir` (the end-to-end resources folder), `skiko.library.path` (the end-to-end Skiko folder), `photopher.repoRoot`. Program arguments: `--target <perfTarget> --count <perfCount> --seed <perfSeed>`. Uses the `PerfRunLock` build service (`maxParallelUsages = 1`), so two runs never overlap even with `--parallel`. `:app-ai:perfReport` `mustRunAfter` `:app-standard:perfReport`. |
| root `perfReport` | Lifecycle task depending on both editions' `perfReport` (standard first). |
| `:app-standard:perfPreChecks` | `JavaExec`, **not limited**, for the implementer (6.4). Same dependencies, classpath, JVM options and system properties as `:app-standard:perfReport`; program arguments add `--pre-checks`, which makes the harness run only steps 1 to 4, 16 and 17 of 6.8.1 and print the "Preview quality" and "JPEG decoding route" sections (the run-conditions header says "pre-checks, not limited"). Standard edition only: the decoder and preview maker are the same in both editions. |
| `:app-standard:runTwoCores`, `:app-ai:runTwoCores` | `TwoCoreRunTask`: the edition's `main` with its runtime classpath, `EditionJvmArgs`, the end-to-end resources and Skiko folders. |
| `:tools:two-cores:startLimited` | `JavaExec` of the launcher in program mode: `-PtwoCoresProgram=<exe>`, optional `-PtwoCoresArgs=<one string, split on spaces>`. |
| `:media:makeHeicTemplate` | `JavaExec`, development only, run by hand, like `makeFixtures` (same native folder property). Writes the template and prints the checks of 6.6.6. |

`EditionJvmArgs.of(maxHeap: String): List<String>` returns `-Xmx<maxHeap>`,
`--enable-native-access=ALL-UNNAMED`, `-XX:-UsePerfData`; the Compose `jvmArgs` and both run
tasks use it, so the options are taken from the edition's settings, never copied.

`.gitignore` gains `photopher-perf-library.properties` and `photopher-perf-manifest.tsv` (the
marker and manifest names), as a second guard behind the generator's refusal of targets inside the
repository.

---

## 5. Classes and interfaces

KDoc on every public type states its contract, threading and side effects (CLAUDE.md rule 2).

### 5.1 core

**`photopher.core.files`**

```kotlin
/** What a listing entry is. A LINK is a symbolic link or junction: never followed or read. */
enum class EntryKind { FILE, DIRECTORY, LINK }

/** One directory entry, from the listing's own data. Times are epoch milliseconds, truncated. */
data class DirEntry(
    val name: String,
    val kind: EntryKind,
    val sizeBytes: Long,
    val modifiedAtMillis: Long,
    val hidden: Boolean,
    val system: Boolean,
) {
    val fingerprint: Fingerprint get() = Fingerprint(sizeBytes, modifiedAtMillis)
}

/** A folder's entries, or why it could not be listed. */
sealed interface ListResult {
    data class Listed(val entries: List<DirEntry>) : ListResult
    data object Absent : ListResult
    data object NotAllowed : ListResult
    data class Failed(val reason: String) : ListResult
}

/** One path's attributes or bytes, or why not. */
sealed interface FileResult<out T> {
    data class Ok<out T>(val value: T) : FileResult<T>
    data object Absent : FileResult<Nothing>
    data object NotAllowed : FileResult<Nothing>
    data class Failed(val reason: String) : FileResult<Nothing>
}

/** The image file names the scan takes. Pure. */
object SupportedFiles {
    /** True when the name's extension, ignoring case, is jpg, jpeg, png, heic, heif or webp. */
    fun isCandidate(fileName: String): Boolean
}
```

`FileResult.Ok<ByteArray>` compares by reference (a `ByteArray` field); tests compare
`contentEquals` on the value.

**`photopher.core.ports`** (new file beside `Ports.kt`):

```kotlin
/**
 * The only way the app lists and reads the user's files. Every function switches to the IO context
 * itself. Nothing here follows a link while listing; reads follow NIO's defaults until the guard
 * arrives. Expected failures are results, never exceptions.
 */
interface FileSystemPort {
    /** The folder's entries, "." and ".." left out. [dir] must be absolute and normalised. */
    suspend fun list(dir: Path): ListResult
    /** The entry for [path] itself, from the same data a listing gives. Opens nothing. */
    suspend fun attributes(path: Path): FileResult<DirEntry>
    /** The whole file's bytes. */
    suspend fun read(path: Path): FileResult<ByteArray>
}
```

Additions to existing ports in `Ports.kt`:

```kotlin
/** A record to write at a location (one item of a batch write). */
data class ImageAtLocation(val location: ImageLocation, val record: ImageRecord)

/** What the catalog holds for one file of a folder, for the walker's comparison. */
data class StoredFile(val id: PhotoId, val nameKey: PathKey, val fingerprint: Fingerprint)

interface CatalogWriter {
    // existing putImageAt stays
    /**
     * Writes every item in one transaction (insert, or update in place keeping ID and choice, as
     * putImageAt does) and returns the photo IDs in the items' order. DiskFull changes nothing.
     */
    suspend fun putImagesAt(items: List<ImageAtLocation>): SaveResult<List<PhotoId>>
}

interface CatalogReader {
    // existing image(id) stays
    /**
     * Every row of the folder at [folderPath] on [drive], whatever its presence; empty when the folder
     * is unknown. [folderPath] is the raw path; the catalog derives its path key with its own policy.
     */
    suspend fun storedFilesIn(drive: DriveIdentity, folderPath: String): List<StoredFile>
}

interface ThumbnailStore {
    // existing put, get stay
    /** Inserts or replaces every preview in one transaction. DiskFull writes none. */
    suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit>
    /** The fingerprint each stored preview of [ids] was made for; IDs with no preview are absent. */
    suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint>
}

/** A rendered preview, or damage. Rendered compares the JPEG by content. */
sealed interface RenderResult {
    data class Rendered(val jpeg: ByteArray) : RenderResult
    data object Damaged : RenderResult
}

interface ThumbnailMaker {
    // existing make(source) stays
    /** Crops [picture] to the centre square and encodes the 240 px preview JPEG at the one fixed quality. Stores nothing. */
    suspend fun render(picture: RgbaPicture): RenderResult
}

sealed interface TargetSize {
    data class Cover(val edge: Int) : TargetSize      // existing
    /** Scaled down so both sides fit, aspect kept; never scaled up. For views. */
    data class FitWithin(val maxWidth: Int, val maxHeight: Int) : TargetSize
}

/** Which decoding path made a picture (for the timing report and the tests). */
enum class DecodeRoute { JPEG_SCALED, JPEG_FULL, SKIA_FULL, HEIC_THUMBNAIL, HEIC_PRIMARY }

sealed interface DecodeResult {
    data class Decoded(val picture: RgbaPicture, val route: DecodeRoute) : DecodeResult   // route is new and required
    data object Damaged : DecodeResult
}

/** The outcome of one analysis. Nothing is kept until a store for it exists. */
sealed interface AnalysisResult {
    data object Done : AnalysisResult
    data class Failed(val reason: String) : AnalysisResult
}

interface PhotoAnalyzer : AutoCloseable {
    suspend fun prepare(): AnalyzerReadiness           // existing
    /** Analyses the processors' decoded [picture]. Switches to its own context. Never throws for bad input. */
    suspend fun analyze(picture: RgbaPicture): AnalysisResult
}
```

### 5.2 platform: C-Files

**Public (`photopher.platform.files`):**

```kotlin
/** Builds the platform's FileSystemPort and raw attribute reader. */
object PlatformFiles {
    /** Windows: the FFM lister; other systems: the portable stub. Calls run on [io]. */
    fun forOs(os: OsFamily, io: CoroutineDispatcher): FileSystemPort
    /** Windows: the FFM reader; other systems: one that answers NotSupported. Blocking. */
    fun rawAttributeReader(os: OsFamily): RawAttributeReader
}

/** Windows attribute bits and reparse tags as the listing gives them. For the file gateway and development tools only. */
data class RawAttributes(val attributeBits: Int, val reparseTag: Int)

sealed interface RawAttributesResult {
    data class Found(val raw: RawAttributes) : RawAttributesResult
    data object Absent : RawAttributesResult
    data class Failed(val reason: String) : RawAttributesResult
    data object NotSupported : RawAttributesResult
}

/** Reads one path's raw attributes without opening or following it. Blocking. */
fun interface RawAttributeReader { fun read(path: Path): RawAttributesResult }

/** The Windows constants the entry rule and the tools use (values from winnt.h). */
object WindowsFileAttributes {
    const val HIDDEN = 0x2; const val SYSTEM = 0x4; const val DIRECTORY = 0x10
    const val REPARSE_POINT = 0x400; const val OFFLINE = 0x1000; const val NOT_CONTENT_INDEXED = 0x2000
    const val RECALL_ON_OPEN = 0x40000; const val RECALL_ON_DATA_ACCESS = 0x400000
    const val TAG_SYMLINK = 0xA000000C.toInt(); const val TAG_MOUNT_POINT = 0xA0000003.toInt()
    /** True for IO_REPARSE_TAG_CLOUD and its sixteen variants: (tag and 0xFFFF0FFF) == 0x9000001A. */
    fun isCloudTag(tag: Int): Boolean
}
```

**Internal (tested in `platform`):**

```kotlin
/** One raw entry as FindFirstFileExW gives it. */
internal data class RawEntry(
    val name: String, val attributes: Int, val reparseTag: Int,
    val sizeHigh: Int, val sizeLow: Int, val lastWriteFileTime: Long,
)

/** The pure rule from raw listing data to the core entry. */
internal object EntryRule {
    /** Null for "." and "..". */
    fun entryOf(raw: RawEntry): DirEntry?
    fun kindOf(attributes: Int, reparseTag: Int): EntryKind
    /** 100 ns intervals since 1601 to epoch milliseconds, rounded down (as NIO's FileTime.toMillis). */
    fun fileTimeToMillis(fileTime: Long): Long
}

/** Path forms for the Windows calls. Both require an absolute, normalised path (IllegalArgumentException otherwise). */
internal object WindowsPaths {
    /** `\\?\C:\a\b`, or `\\?\UNC\server\share\a` for a network path; an already prefixed path is kept. */
    fun longPath(path: Path): String
    /** The long path plus `\*` (`\\?\C:\*` for a drive root). */
    fun listingPattern(dir: Path): String
}

/** What the listed folder itself turned out to be, when FindFirstFileExW fails. */
internal enum class FolderState { IS_FOLDER, MISSING, NOT_A_FOLDER, UNKNOWN }

/** Maps a failed FindFirstFileExW to a listing result. */
internal object FindErrors {
    fun listResultFor(errorCode: Int, folder: FolderState): ListResult
}

/**
 * One listed entry with the raw bits it came from. The raw bits stay inside platform so the
 * online-only probe (a later feature) can use them without another system call. Null on the
 * portable stub.
 */
internal data class ListedEntry(val entry: DirEntry, val raw: RawAttributes?)

/** A folder's listed entries with their raw bits, or why not (Absent, NotAllowed or Failed). */
internal sealed interface RawListResult {
    data class Listed(val entries: List<ListedEntry>) : RawListResult
    data class NotListed(val problem: ListResult) : RawListResult   // never ListResult.Listed
}

/** The platform part that lists and reads one entry. Blocking. */
internal interface Lister {
    fun list(dir: Path): RawListResult
    fun entry(path: Path): FileResult<ListedEntry>
}

/** The file-system port's implementation: a Lister plus NIO reads; every call switches to [io]. */
internal class LocalFiles(lister: Lister, io: CoroutineDispatcher, maxReadBytes: Long = Int.MAX_VALUE - 8L) : FileSystemPort
```

`LocalFiles` maps `RawListResult.Listed` to `ListResult.Listed(entries.map { it.entry })` (order
kept), `NotListed(p)` to `p`, and `entry` results to `DirEntry` the same way. `maxReadBytes` is a
constructor parameter so the "too large to read" branch is unit-testable with a small limit.

Internal classes, no signatures: `WindowsLister` (FFM downcalls, one role: raw find data, then
`EntryRule`, keeping the raw bits in `ListedEntry`), `WindowsRawAttributes` (implements
`RawAttributeReader` with the same find call), `PortableLister` (`Files.newDirectoryStream` +
`NOFOLLOW_LINKS`), `Kernel32` (the hand-written downcall handles, with call-state capture of
`GetLastError`).

### 5.3 data

`CatalogDb` implements the two new port functions and gains:

```kotlin
/** The result of SQLite's quick_check. */
sealed interface QuickCheckResult {
    data object Ok : QuickCheckResult
    /** The check's own messages, or the error that stopped it. */
    data class Problems(val messages: List<String>) : QuickCheckResult
}

class CatalogDb {
    /** PRAGMA quick_check on its own read connection, on the IO context. Never throws for damage. */
    suspend fun quickCheck(): QuickCheckResult
    /** VACUUM INTO [to] on the IO context. [to] must not exist (IllegalArgumentException). DiskFull leaves no file at [to]. */
    suspend fun compactCopy(to: Path): SaveResult<Unit>
}
```

`ThumbStore` implements `putAll` and `previewFingerprints`.

### 5.4 media

```kotlin
class PictureDecoder(
    private val heic: HeicDecoder,
    private val cpu: CoroutineDispatcher,
    /** Use scaled JPEG decoding for reduced-size targets. Has effect only when [SCALED_JPEG_OFFERED]. */
    private val scaledJpeg: Boolean = SCALED_JPEG_IN_USE,
) : ImageDecoder {
    companion object {
        /** Whether the pinned Skiko's documented codec API decodes a JPEG at 1/8 steps; fixed by the implementer after 16.1. */
        const val SCALED_JPEG_OFFERED: Boolean
        /** Offered and measured faster at 12 MP and 48 MP (2.1, question 3); never true when not offered. */
        const val SCALED_JPEG_IN_USE: Boolean
    }
}

/** libjpeg-turbo's scaled sizes. Pure. */
internal object JpegScaleStep {
    /** The smallest k in 1..8 with ceil(width*k/8) >= minWidth and ceil(height*k/8) >= minHeight; 8 when none smaller does. */
    fun eighths(width: Int, height: Int, minWidth: Int, minHeight: Int): Int
    /** (ceil(width*k/8), ceil(height*k/8)). */
    fun scaledSize(width: Int, height: Int, k: Int): PixelSize
}

object CoverScaling {
    // existing coverSize, centreSquare stay
    /** Largest size with the aspect kept that fits [maxWidth] x [maxHeight], never larger than the picture; each side at least 1, rounded to nearest. */
    fun fitWithin(width: Int, height: Int, maxWidth: Int, maxHeight: Int): PixelSize
}

class PreviewMaker : ThumbnailMaker {
    // make(source) now decodes, then uses render; behaviour unchanged
    override suspend fun render(picture: RgbaPicture): RenderResult          // at PreviewSpec.JPEG_QUALITY
    /** For the timing harness's quality sweep only. [quality] in 1..100. */
    suspend fun renderAtQuality(picture: RgbaPicture, quality: Int): RenderResult
}
```

`HeicDecodeResult.Decoded` gains `val source: HeicSource` with `enum class HeicSource { THUMBNAIL, PRIMARY }`.

Fixture maker (development-only `fixtureMaker` source set): a second entry point
`MakeHeicTemplate.kt` (`main(args)`: one argument, the output folder). `HeicWriter.Options` gains
`grid: Boolean` (6.6.6).

### 5.5 services: the pipeline

```kotlin
/** One tracked root of a scan: its path (absolute, normalised) and its drive's identity. */
data class ScanRoot(val path: Path, val drive: DriveIdentity)
data class ScanScope(val roots: List<ScanRoot>)

data class PipelineSettings(
    val readers: Int = 8,
    val processors: Int,
    val bytesQueuedPerProcessor: Int = 2,
    val batchSize: Int = 256,
    val partBatchAfter: Duration = 1.seconds,
    val walkQueue: Int = 4096,
) {
    /** The most files whose bytes are held at once: readers + processors x (1 + bytesQueuedPerProcessor). */
    val maxFilesHeld: Int
}

/** Why the walker sent a file on. */
enum class PendingReason { NEW, CHANGED, NO_PREVIEW, STALE_PREVIEW }

/** A file the walker sends on (also the input of processOnly). */
data class PendingFile(val path: Path, val location: ImageLocation, val fingerprint: Fingerprint, val reason: PendingReason)

data class PipelineProgress(val found: Int, val unchanged: Int, val processed: Int, val written: Int)

fun interface ProgressSink {
    fun update(progress: PipelineProgress)
    companion object { val NONE: ProgressSink }
}

data class WalkSummary(
    val foldersListed: Int, val foldersNotListed: Int, val linksPassed: Int, val otherFilesPassed: Int,
    val found: Int, val unchanged: Int, val pending: Map<PendingReason, Int>,
)

data class ProcessSummary(
    val processed: Int,                         // files that produced a row and a preview
    val processedByFormat: Map<ImageFormat, Int>,
    val routes: Map<DecodeRoute, Int>,
    val damaged: Int,                           // details or decode or render gave Damaged
    val readProblems: Int,                      // read gave Absent, NotAllowed or Failed
    val analyzerFailures: Int,
)

data class PipelineSummary(val walk: WalkSummary, val process: ProcessSummary, val rowsWritten: Int, val previewsWritten: Int, val batches: Int)

sealed interface PipelineResult {
    data class Finished(val summary: PipelineSummary) : PipelineResult
    /** A catalog or preview write found the disk full; what was committed before stays. */
    data class StoppedDiskFull(val summary: PipelineSummary) : PipelineResult
}

/**
 * The scanner's walk-and-process part: walker, readers, processors, analyzers, batch writer, joined by
 * bounded channels. Stateless between calls; one call at a time. Applies no rules: every row is
 * written as a photo, nothing is marked missing, hidden and system folders are walked.
 */
class ScanPipeline(
    files: FileSystemPort,
    metadata: MetadataReader,
    decoder: ImageDecoder,
    thumbnails: ThumbnailMaker,
    catalogReader: CatalogReader,
    catalogWriter: CatalogWriter,
    previews: ThumbnailStore,
    analyzers: List<PhotoAnalyzer>,
    pathKeys: PathKeyPolicy,
    dispatchers: AppDispatchers,
    settings: PipelineSettings,
) {
    /** The whole pipeline over [scope]. Cancellable (9). */
    suspend fun run(scope: ScanScope, progress: ProgressSink = ProgressSink.NONE): PipelineResult
    /** The walker alone, with its comparison; reads and writes nothing else. */
    suspend fun walkOnly(scope: ScanScope): WalkSummary
    /** Readers, processors and analyzers on [files]; results are counted and dropped, nothing is written. */
    suspend fun processOnly(files: List<PendingFile>): ProcessSummary
}
```

Internal stage classes, one role each, no signatures: `Walker` (lists depth first, compares,
sends `PendingFile`s), `FileReaders` (reads bytes through `FileSystemPort`), `Processors` (details,
one decode at the preview's cover size, render), `AnalyzerStage` (runs each analyzer on the decoded
picture, on the AI context), `BatchWriter` (batches, catalog transaction then preview transaction),
`SummaryCounter` (thread-safe counts behind the summaries).

```mermaid
classDiagram
    class ScanPipeline {
        +run(scope, progress) PipelineResult
        +walkOnly(scope) WalkSummary
        +processOnly(files) ProcessSummary
    }
    ScanPipeline --> Walker
    ScanPipeline --> FileReaders
    ScanPipeline --> Processors
    ScanPipeline --> AnalyzerStage
    ScanPipeline --> BatchWriter
    Walker --> FileSystemPort
    Walker --> CatalogReader
    Walker --> ThumbnailStore
    FileReaders --> FileSystemPort
    Processors --> MetadataReader
    Processors --> ImageDecoder
    Processors --> ThumbnailMaker
    AnalyzerStage --> PhotoAnalyzer
    BatchWriter --> CatalogWriter
    BatchWriter --> ThumbnailStore
    LocalFiles ..|> FileSystemPort
    CatalogDb ..|> CatalogReader
    CatalogDb ..|> CatalogWriter
    ThumbStore ..|> ThumbnailStore
    PictureDecoder ..|> ImageDecoder
    PreviewMaker ..|> ThumbnailMaker
    ExifMetadataReader ..|> MetadataReader
    ClipImageEmbedder ..|> PhotoAnalyzer
```

### 5.6 ai

```kotlin
/** CLIP's image preprocessing. Pure. */
object ClipPreprocessing {
    const val EDGE = 224
    val MEAN = floatArrayOf(0.48145466f, 0.4578275f, 0.40821073f)
    val STD = floatArrayOf(0.26862954f, 0.26130258f, 0.27577711f)
    /** 3 x 224 x 224 floats, channel planes R, G, B, row-major (6.5). */
    fun toInput(picture: RgbaPicture): FloatArray
}

/** One run of the image encoder. Embedded compares by content. */
sealed interface ClipRunResult {
    data class Embedded(val vector: FloatArray) : ClipRunResult
    data class Failed(val reason: String) : ClipRunResult
}

/** What the embedder needs from the model; ClipModel implements it, tests fake it. */
interface ClipImageEncoder : AutoCloseable {
    fun open(): ClipOpenResult
    /** Runs the encoder on one preprocessed input (150,528 floats). Blocking. Failed when not open. */
    fun imageEmbedding(input: FloatArray): ClipRunResult
}

class ClipModel(imageEncoderFile: Path, intraOpThreads: Int = 2) : ClipImageEncoder
class ClipImageEmbedder(model: ClipImageEncoder, aiContext: CoroutineDispatcher) : PhotoAnalyzer
```

### 5.7 app-shared: the scan wiring

```kotlin
/** How many workers each context has; built from the same numbers as the dispatchers. */
data class WorkerCounts(val io: Int, val cpu: Int)

object ProductionDispatchers {
    // existing cpuWorkers, create stay
    /** io = 8, cpu = cpuWorkers(hardwareThreads). */
    fun workerCounts(hardwareThreads: Int = Runtime.getRuntime().availableProcessors()): WorkerCounts
}

/** The opened stores and the HEIC decoder. Closes each once, previews before the catalog. */
class RootParts(val catalog: CatalogDb, val previews: ThumbStore, val heic: HeicDecoder) : AutoCloseable {
    companion object {
        /** Catalog first, then previews with its identity, then libheif; a failure closes what was opened. Blocking. */
        fun open(dirs: AppDirs, openers: RootOpeners): RootPartsResult
    }
}

sealed interface RootPartsResult {
    data class Opened(val parts: RootParts) : RootPartsResult
    data class Failed(val problem: StartProblem) : RootPartsResult
}

/** The parts the scan wiring built (the harness uses each one). */
data class ScanAssembly(
    val pipeline: ScanPipeline,
    val files: FileSystemPort,
    val metadata: MetadataReader,
    val decoder: PictureDecoder,
    val previewMaker: PreviewMaker,
)

/** The composition root's scan wiring: builds the pipeline with its real collaborators. The only place that does. */
object ScanWiring {
    fun build(
        parts: RootParts,
        files: FileSystemPort,
        features: EditionFeatures,
        pathKeys: PathKeyPolicy,
        dispatchers: AppDispatchers,
        workers: WorkerCounts,
        scaledJpeg: Boolean = PictureDecoder.SCALED_JPEG_IN_USE,
    ): ScanAssembly
}
```

`AppRoot.open` is rewritten over `RootParts.open` with the same observable behaviour (12).

### 5.8 tools:photo-texture

```kotlin
/** Photo-like texture: gradients, shapes and noise at several scales. Deterministic per seed. */
object PhotoTexture {
    /** A width x height picture decided only by [seed]. The caller closes the Image. */
    fun draw(width: Int, height: Int, seed: Long): org.jetbrains.skia.Image
}
```

### 5.9 tools:perf-dataset (C-PerfData)

**Plan (`photopher.tools.perfdata.plan`), pure:**

```kotlin
enum class FileKind { PHOTO, NON_PHOTO, DAMAGED }
enum class PictureKind { JPEG_PHOTO, HEIC_PHOTO, ICON_PNG, SCREENSHOT_PNG, GRAPHIC_PNG, DAMAGED_JPEG }
data class Gps(val latitude: Double, val longitude: Double)
data class PlannedDetails(val takenAt: LocalDateTime?, val camera: Camera, val orientation: Orientation, val gps: Gps?)

data class PlannedFile(
    val index: Int,
    /** From the library folder, '/' separated. */
    val relativePath: String,
    /** Folders (from the library folder, '/' separated) on this file's path that must be hidden. */
    val hiddenFolders: List<String>,
    val kind: FileKind,
    val picture: PictureKind,
    val details: PlannedDetails,
    /** Whole seconds, as epoch milliseconds. */
    val modifiedAtMillis: Long,
    val pictureSeed: Long,
)

/** Every file depends only on (generator version, seed, index). */
class LibraryPlan(val seed: Long, val photoSize: PixelSize = PixelSize(4000, 3000)) {
    fun file(index: Int): PlannedFile
    companion object {
        const val GENERATOR_VERSION: Int = 1
        /** The 15 camera pairs (6.6.2). */
        val CAMERAS: List<Camera>
    }
}

data class MutationRound(
    val round: Int, val sharePercent: Double,
    val changed: List<Int>, val replaced: List<Int>, val deleted: List<Int>, val restored: List<Int>,
)

object MutationPlan {
    /** Round [round] given the earlier rounds (replayed from the marker). Lists sorted ascending. */
    fun round(plan: LibraryPlan, count: Int, round: Int, sharePercent: Double, earlier: List<MutationRound>): MutationRound
    /** What a changed or replaced file becomes in [round]. */
    fun mutated(file: PlannedFile, round: Int, replaced: Boolean): PlannedFile
}
```

**HEIC (`photopher.tools.perfdata.heic`), pure:**

```kotlin
/** Where a field's bytes are in the file: one or more (offset, length) pieces, in order. */
data class FileSpan(val pieces: List<LongRange>) { val length: Int }

data class ExifFields(val dateTimeOriginal: FileSpan, val make: FileSpan, val model: FileSpan)

sealed interface LocateResult {
    data class Found(val fields: ExifFields) : LocateResult
    data class NotFound(val reason: String) : LocateResult
}

enum class Padding { NUL, SPACE }
data class ExifValues(val takenAt: LocalDateTime?, val make: String, val model: String, val padding: Padding)

object HeicExifPatcher {
    /** Finds the Exif item through meta/iinf/iloc and the three fields in its TIFF block. */
    fun locate(heic: ByteArray): LocateResult
    /** A copy of [heic] with the fields overwritten in place (6.6.4). Same length. */
    fun patch(heic: ByteArray, fields: ExifFields, values: ExifValues): ByteArray
}
```

**Files, marker, manifest, guard (`files`, `guard`):**

```kotlin
data class ManifestEntry(
    val relativePath: String, val kind: FileKind, val format: ImageFormat,
    val takenAt: LocalDateTime?, val camera: Camera, val orientation: Orientation, val gps: Gps?,
    val sizeBytes: Long, val modifiedAtMillis: Long,
)

object ManifestFile {
    const val NAME = "photopher-perf-manifest.tsv"
    fun write(target: Path, entries: List<ManifestEntry>)
    /** Null when missing or unreadable. */
    fun read(target: Path): List<ManifestEntry>?
}

data class RoundRecord(val round: Int, val sharePercent: Double)
data class LibraryMarker(val generatorVersion: Int, val seed: Long, val count: Int, val finished: Boolean, val rounds: List<RoundRecord>)

sealed interface MarkerRead {
    data class Found(val marker: LibraryMarker) : MarkerRead
    data object Missing : MarkerRead
    data object Unreadable : MarkerRead
}

object MarkerFile {
    const val NAME = "photopher-perf-library.properties"
    /** Atomic: written to NAME + ".tmp", then moved over. */
    fun write(target: Path, marker: LibraryMarker)
    fun read(target: Path): MarkerRead
}

sealed interface Refusal {
    data class InsideRepository(val repoRoot: Path) : Refusal
    data class ContainsRepository(val repoRoot: Path) : Refusal
    data class HoldsOtherFiles(val names: List<String>) : Refusal      // at most 10 names, sorted
    data class SyncedFolder(val evidence: String) : Refusal
    data object NotAFolder : Refusal
}

/** Refuses targets the generator must not write to, before anything is written. Blocking; reads names and attributes only. */
class TargetGuard(repoRoot: Path, attributes: RawAttributeReader, environment: (String) -> String?) {
    /** Null when [target] may be used. */
    fun check(target: Path): Refusal?
}
```

**The public face the harness uses (`photopher.tools.perfdata`):**

```kotlin
data class LibraryRequest(val target: Path, val count: Int, val seed: Long)

data class GeneratedLibrary(
    val target: Path, val libraryDir: Path, val runsDir: Path,
    val seed: Long, val count: Int, val generatorVersion: Int,
    val manifest: List<ManifestEntry>,
)

sealed interface PrepareResult {
    /** [made] files written now; [restored] files put back from earlier mutation rounds. */
    data class Ready(val library: GeneratedLibrary, val made: Int, val restored: Int) : PrepareResult
    data class Refused(val refusal: Refusal) : PrepareResult
}

/** An existing finished library, for mutating from the command line. */
sealed interface ExistingResult {
    data class Found(val library: GeneratedLibrary) : ExistingResult
    /** No marker, an unfinished library, or another version, seed or count; [reason] says which. */
    data class NotMatching(val reason: String) : ExistingResult
    data class Refused(val refusal: Refusal) : ExistingResult
}

data class MutationSummary(val round: Int, val changed: Int, val replaced: Int, val deleted: Int, val restored: Int)

/** Makes, reuses and restores generated libraries. Blocking; uses up to [parallelism] threads. */
class PerfLibraries(
    repoRoot: Path,
    attributes: RawAttributeReader,
    environment: (String) -> String?,
    parallelism: Int,
    log: (String) -> Unit,
    photoSize: PixelSize = PixelSize(4000, 3000),
) {
    fun prepare(request: LibraryRequest): PrepareResult
    /** The finished library matching [request], without writing anything. */
    fun existing(request: LibraryRequest): ExistingResult
    /** Bytes under the target folder (library and runs). */
    fun sizeOnDisk(library: GeneratedLibrary): Long
}

/** Applies one mutation round to a finished library and records it in the marker. Blocking. */
class LibraryMutator(parallelism: Int, log: (String) -> Unit, photoSize: PixelSize = PixelSize(4000, 3000)) {
    fun mutate(library: GeneratedLibrary, sharePercent: Double): MutationSummary
}
```

Both use the same internal file makers and `LibraryWriter`, so a file made by either is identical
for the same plan entry.

**Command line:**

```kotlin
data class GeneratorArgs(val target: Path, val count: Int, val seed: Long, val mutateSharePercent: Double?)

sealed interface ParsedArgs {
    data class Parsed(val args: GeneratorArgs) : ParsedArgs
    data class Invalid(val message: String) : ParsedArgs
}

object GeneratorArgsParser { fun parse(args: Array<String>): ParsedArgs }

/**
 * The generator's command line (6.6.10). Returns the exit code: 0 done, 2 invalid arguments,
 * refused target or (for --mutate) no matching library. `main` passes the real values and exits.
 */
fun runGenerator(
    args: Array<String>, repoRoot: Path, attributes: RawAttributeReader,
    environment: (String) -> String?, out: (String) -> Unit,
    photoSize: PixelSize = PixelSize(4000, 3000),
): Int
```

Internal, no signatures: `JpegPhotoMaker` (texture, Skia JPEG at quality 90, Exif through Commons
Imaging), `PngMaker` (icons, screenshots, graphics), `DamagedMaker`, `HeicCopier` (template +
patcher), `LibraryWriter` (parallel writing, `.part` files, times, hidden attribute),
`SyncedFolderCheck` (environment and raw attributes; used by `TargetGuard`), `GeneratorMain`.

### 5.10 tools:two-cores

```kotlin
/** One physical core from GetLogicalProcessorInformationEx. */
data class PhysicalCore(val efficiencyClass: Int, val group: Int, val logicalMask: Long, val smt: Boolean)

sealed interface CoreChoice {
    data class Chosen(val cores: List<PhysicalCore>, val mask: Long) : CoreChoice
    data class TooFewCores(val found: Int) : CoreChoice
}

/** The rule of 6.7.1. Pure. */
object CorePicker { fun pick(cores: List<PhysicalCore>): CoreChoice }

/** Parses and reads the processor topology. */
object ProcessorTopology {
    /** Parses a RelationProcessorCore buffer (records walked by their Size field). Pure. */
    fun parse(buffer: ByteArray): List<PhysicalCore>
    /** Windows only (FFM); null elsewhere or when the call fails. */
    fun read(): List<PhysicalCore>?
}

object AffinityMask {
    /** Upper-case hex without prefix, for `start /affinity`. Unsigned (`toULong().toString(16)`), so bit 63 gives 8000000000000000, never a minus sign. */
    fun hex(mask: Long): String
    fun processorCount(mask: Long): Int
}

/** This process's affinity, through GetProcessAffinityMask. Null when not Windows or on failure. */
object ProcessAffinity { fun currentProcessorCount(): Int? }

/** The processor's marketing name from the registry (ProcessorNameString). Null when unreadable. */
object ProcessorName { fun read(): String? }

/** Java argument files. */
object ArgFile {
    /** One argument per line, each in double quotes, with backslashes and quotes escaped by a backslash. */
    fun lines(args: List<String>): List<String>
}

sealed interface LaunchRequest {
    /** Start a JVM: [java] executable, then [javaArgs] (options, -cp, main class, program arguments), through an argument file in [argFileDir]. */
    data class Java(val java: Path, val javaArgs: List<String>, val argFileDir: Path) : LaunchRequest
    /** Start any program with its arguments. */
    data class Program(val program: Path, val args: List<String>) : LaunchRequest
}

object LauncherArgs {
    /** `--java <exe> --argfile-dir <dir> -- <args...>` or `--program <exe> -- <args...>`. */
    fun parse(args: Array<String>): LaunchRequest?
}
```

Internal: `TwoCoreLauncher` (main: pick, build the command, start, wait, return the child's exit
code), `Kernel32Topology` (the downcalls).

### 5.11 tools:perf-report (C-PerfReport) and the edition entries

```kotlin
enum class Edition { STANDARD, AI }

/**
 * The harness: runs every measurement of HLD 6.5 for one edition and prints and saves the report.
 * Returns the process exit code: 0 done, 2 invalid arguments or refused target, 3 could not start.
 */
fun runPerfReport(args: Array<String>, edition: Edition, buildFeatures: (EditionContext) -> EditionFeatures): Int
```

Edition entries (each edition's `perfReport` source set), one line each:
`photopher.app.standard.perf.main` calls `exitProcess(runPerfReport(args, Edition.STANDARD) { EditionFeatures(emptyList()) })`;
`photopher.app.ai.perf.main` calls `exitProcess(runPerfReport(args, Edition.AI, ::aiEditionFeatures))`.

Pure parts, tested:

```kotlin
/** An estimate as a range. */
data class Estimate(val low: Double, val high: Double) {
    companion object {
        fun about(x: Double): Estimate       // 0.75x .. 1.25x
        fun under(x: Double): Estimate       // 0 .. x
        fun range(low: Double, high: Double): Estimate
    }
}

object Words {
    /** margin = target / measured: >= 1.5 "within target"; >= 1.0 "within target, little margin"; else "misses target". measured <= 0 counts as within target. */
    fun againstTarget(target: Double, measured: Double): String
    /** measured <= high: "as estimated"; else "slower than estimated (n times)", n = measured / high to one decimal, '.' separator. */
    fun againstEstimate(estimate: Estimate, measured: Double): String
}

object Scaling {
    /** A total measured over [count] files, scaled linearly to 50,000. */
    fun toFiftyThousand(measuredTotal: Double, count: Int): Double
    /** "(worked out from <count> files, not measured)", count with thousands separators ','. */
    fun workedOutNote(count: Int): String
}

object QualityChoice {
    /** The highest quality whose average is at most [limitBytes]; null when none is. */
    fun highestWithin(averageBytesByQuality: Map<Int, Double>, limitBytes: Double): Int?
}

enum class AntivirusExclusion { EXCLUDED, NOT_EXCLUDED, UNKNOWN }

object DefenderExclusions {
    /** Reads the output of `(Get-MpPreference).ExclusionPath` (6.8.2). */
    fun interpret(output: String?, exitCode: Int?, target: Path): AntivirusExclusion
}

data class RunConditions(
    val edition: Edition,
    val logicalProcessorsSeen: Int,
    val affinityProcessors: Int?,           // from ProcessAffinity
    val launcherMask: String?,              // system property photopher.twoCores.mask
    val cpuWorkers: Int,
    val ioWorkers: Int,
    val heapLimitBytes: Long,
    val javaVersion: String,
    val processorName: String?,
    val seed: Long, val count: Int, val generatorVersion: Int,
    val scaledJpegOffered: Boolean,
    val scaledJpegUsed: Boolean,
    val libraryNotIndexed: Boolean?,
    val antivirus: AntivirusExclusion,
)

object RunConditionsText {
    /** True only when the launcher's mask is present, the affinity is known and at most 4, and at most 4 processors are seen. */
    fun limitedToTwoCores(conditions: RunConditions): Boolean
    /** The report's header lines (6.8.5), warnings first. */
    fun lines(conditions: RunConditions): List<String>
}

object Samples {
    /** The first [size] PHOTO entries, by name, of the folder that holds the most PHOTO entries. */
    fun screenful(manifest: List<ManifestEntry>, size: Int = 100): List<ManifestEntry>
    /** The first [size] PHOTO entries of [format], in manifest order. */
    fun ofFormat(manifest: List<ManifestEntry>, format: ImageFormat, size: Int = 500): List<ManifestEntry>
    /** [size] PHOTO entries, JPEG and HEIC in the manifest's proportion, each format's evenly spaced in manifest order. */
    fun forQualitySweep(manifest: List<ManifestEntry>, size: Int = 1000): List<ManifestEntry>
}

/** Median decode times (ms) of the scaled-decoding step; scaled ones null when not offered. */
data class DecodeTimes(val full12Mp: Double, val full48Mp: Double, val scaled12Mp: Double?, val scaled48Mp: Double?)

/** The "JPEG decoding route" section (6.8.4). Pure. */
object JpegRouteSection {
    fun projectedMsAt48Mp(firstScanWallMsPerFile: Double, times: DecodeTimes, scaledInUse: Boolean): Double
    /** [firstScanWallMsPerFile] null (pre-checks): the projection and owner lines are left out. */
    fun lines(times: DecodeTimes, offered: Boolean, scaledInUse: Boolean, firstScanWallMsPerFile: Double?, targetMs: Double): List<String>
}

/** The report's fixed sections and its assembly (6.8.5). Pure. */
object ReportText {
    fun qualityLines(averageBytesByQuality: Map<Int, Double>, qualityInUse: Int): List<String>
    fun leavesOutLines(): List<String>
    fun endLines(target: Path, sizeOnDiskBytes: Long, antivirus: AntivirusExclusion, libraryNotIndexed: Boolean?): List<String>
    /** [header] (warnings and run conditions, from RunConditionsText) then the sections in 6.8.5's order, titled and wrapped. */
    fun assemble(header: List<String>, measurements: List<String>, quality: List<String>, route: List<String>, end: List<String>): List<String>
}
```

Internal: `ProcessMeter` (wall, process CPU, peak heap, peak committed memory with a 250 ms
sampler; **no unit test**: it only reads JVM management beans and a clock, so it is proven at run
time, by the owner's gate run and 16.12), `PerfRun` (the steps of 6.8.1), `ReportFile`.

### 5.12 tools:source-rules (Java)

- `Rules.FILE_OPENING` (`List<Pattern>`), `Rules.KOTLIN_IO_ON_FILES` (`List<Pattern>`), the patterns
  of 6.9.
- `final class FileOpeningRule`: `static List<String> findMatches(Path root, Path file)` applies
  both lists (the second only when the file qualifies, 6.9); `static final Map<String, String>
  ALLOWED_OWNERS` (path prefix relative to the repository, with `/` separators, mapped to its
  reason); `static boolean inScope(Path relative)`.
- `final class SourceSetCoverage`: `static Optional<Set<Rule>> coverageOf(Path relativeSourceSet)`
  (empty when the module or set name is unknown), `enum Rule { NETWORKING, IDS, FILE_OPENING }`,
  `static List<Path> sourceSetsUnder(Path repoRoot)`.
- Tests: `NoFileOpeningOutsideFilesTest`, `SourceSetCoverageTest`, additions to `RuleMatchersTest`.
  Names are carried in `@DisplayName` (11.12).

---

## 6. Behaviour

### 6.1 C-Files

**6.1.1 Listing (`LocalFiles.list`).**
1. `dir` must be absolute and normalised; otherwise `IllegalArgumentException` (a programming
   error, not an expected failure).
2. Windows: `FindFirstFileExW(listingPattern(dir), FindExInfoBasic, &data, FindExSearchNameMatch,
   NULL, FIND_FIRST_EX_LARGE_FETCH)`, then `FindNextFileW` until `ERROR_NO_MORE_FILES` (18), then
   `FindClose` (always, also on failure or cancellation of the caller). Each `WIN32_FIND_DATAW`
   becomes a `RawEntry`: attributes at offset 0, last-write `FILETIME` at 20 (low DWORD then high),
   `nFileSizeHigh` at 28, `nFileSizeLow` at 32, `dwReserved0` (the reparse tag) at 36, `cFileName`
   (UTF-16, NUL-terminated, 260 units) at 44; the struct is 592 bytes. `EntryRule.entryOf` makes
   the entry; `null` (dot entries) is dropped. Each entry is kept with
   `RawAttributes(attributes, tag)` in a `ListedEntry` (tag 0 unless `REPARSE_POINT` is set).
3. A `FindFirstFileExW` failure: the error code comes from the linker's call-state capture.
   `FindErrors.listResultFor(code, folderState)`, where `folderState` is found (only for code 2) by
   `entry(dir)`: Found DIRECTORY gives `IS_FOLDER`, Found other kind `NOT_A_FOLDER`, Absent
   `MISSING`, else `UNKNOWN`:

   | Code | Folder state | Result |
   |---|---|---|
   | 2 `ERROR_FILE_NOT_FOUND` | `IS_FOLDER` | `Listed(emptyList())` (an empty drive root has no dot entries) |
   | 2 | `MISSING` | `Absent` |
   | 2 | `NOT_A_FOLDER` | `Failed("not a folder")` |
   | 2 | `UNKNOWN` | `Failed("could not list (code 2)")` |
   | 3 `ERROR_PATH_NOT_FOUND` | any | `Absent` |
   | 5 `ERROR_ACCESS_DENIED` | any | `NotAllowed` |
   | 267 `ERROR_DIRECTORY` | any | `Failed("not a folder")` |
   | any other | any | `Failed("could not list (code <n>)")` |

   A failure of `FindNextFileW` other than 18 gives `Failed("listing stopped (code <n>)")`, never
   a partial list.
4. Portable stub: `Files.newDirectoryStream(dir)`; each child's
   `readAttributes(BasicFileAttributes, NOFOLLOW_LINKS)`: symbolic link gives `LINK`, directory
   `DIRECTORY`, anything else `FILE`; `hidden` = name starts with "."; `system` = false; size and
   `lastModifiedTime().toMillis()`. `NoSuchFileException` gives `Absent`, `AccessDeniedException`
   `NotAllowed`, `NotDirectoryException` `Failed("not a folder")`, other `IOException`
   `Failed(message)`. A child whose attributes can't be read is left out of the listing.

**6.1.2 The entry rule (`EntryRule`).**
- `kindOf`: if `REPARSE_POINT` is set and the tag is `TAG_SYMLINK` or `TAG_MOUNT_POINT`, `LINK`;
  otherwise `DIRECTORY` if the directory bit is set, else `FILE`. The tag is read only when
  `REPARSE_POINT` is set (`dwReserved0` is undefined otherwise).
- `hidden` = `HIDDEN` bit; `system` = `SYSTEM` bit.
- size = `(sizeHigh as unsigned) shl 32 or (sizeLow as unsigned)`.
- `fileTimeToMillis(ft) = floorDiv(ft - 116_444_736_000_000_000, 10_000)`.
- `"."` and `".."` give `null`.

**6.1.3 `attributes(path)`.** Windows: `FindFirstFileExW` on `longPath(path)` itself (no
wildcard), `FindClose`, then the entry rule; the entry's `name` is the name Windows reports. A
drive root (`C:\`) uses `GetFileAttributesExW` and gives `DIRECTORY`, size 0, its last-write time,
hidden and system bits. Errors 2 and 3 give `Absent`, 5 `NotAllowed`, others `Failed`. Portable:
`readAttributes(path, NOFOLLOW_LINKS)` with the stub's rules. The fingerprint equals the one the
parent's listing gives for the same entry.

**6.1.4 `read(path)`.** NIO `Files.readAllBytes`. `NoSuchFileException` gives `Absent`;
`AccessDeniedException` `NotAllowed`; any other `IOException` `Failed(message)`; a file larger than
`maxReadBytes` (default `Int.MAX_VALUE - 8`) bytes gives `Failed("too large to read")` without
allocating (the size is taken from `entry(path)` before reading). Follows links
(the open-time link rule arrives with the guard in F02). No online-only probe yet.

**6.1.5 Raw attributes (`RawAttributeReader`).** Windows: the same find call on the exact path
(drive root: `GetFileAttributesExW`, tag 0). `RawAttributes(attributes, tag)` with the tag 0 unless
`REPARSE_POINT` is set. Absent for codes 2 and 3; `Failed` otherwise. Portable: `NotSupported`.

### 6.2 The pipeline

**6.2.1 Shape.** `run` creates one `coroutineScope`:
- walker (1 coroutine on IO) → channel `walkQueue` → readers (`readers` coroutines on IO) →
  channel of capacity `processors × bytesQueuedPerProcessor` → processors (`processors` coroutines
  on CPU) → if analyzers exist: channel of capacity `processors` → analyzer stage (1 coroutine on
  AI) → writer channel of capacity `batchSize` → batch writer (1 coroutine on IO; store writes
  switch to the writer context themselves).
- With no analyzers there is no analyzer stage and no channel for it: processors send to the
  writer channel.
- Each stage closes its output channel when all its workers have finished; the writer finishes
  after its input closes and the last part batch is written.
- Problems never leave a stage as exceptions: each becomes a per-file result item sent to the
  writer (which does all counting) or counted in place (walker counts).

**6.2.2 Walker.** For each root in order: list it (failure: `foldersNotListed + 1`, next root).
Depth first with an explicit stack; for each listed folder:
1. Entries: `LINK` gives `linksPassed + 1`; `FILE` whose name fails `SupportedFiles.isCandidate`
   gives `otherFilesPassed + 1`; candidate `FILE` gives `found + 1` (progress updated);
   `DIRECTORY` is pushed (hidden and system folders included in F01).
2. If the folder has candidate files: `storedFilesIn(root.drive, folder.toString())` once (it is
   given the raw path; the catalog derives the folder's path key itself with its `PathKeyPolicy`,
   exactly as `putImageAt` does, so both always agree), mapped by
   `nameKey`; then `previewFingerprints(ids of stored rows whose fingerprint equals the listed one)`
   once.
3. Per candidate file, with `nameKey = pathKeys.keyOf(name)` and the listed fingerprint `fp`:
   - no stored row: `NEW`;
   - stored fingerprint ≠ `fp`: `CHANGED`;
   - no preview: `NO_PREVIEW`;
   - preview fingerprint ≠ `fp`: `STALE_PREVIEW`;
   - else unchanged: `unchanged + 1`, nothing sent.
   A sent file is `PendingFile(folder.resolve(name), ImageLocation(root.drive, folder.toString(), name), fp, reason)`.
4. Subfolders are listed after the folder's own files are sent (a listing failure of a subfolder:
   `foldersNotListed + 1`, the walk goes on). `foldersListed` counts successful listings.

**6.2.3 Readers.** Each takes a `PendingFile`, calls `files.read(path)`:
- `Ok`: sends (file, bytes) on; the send suspends while the queue is full, so a blocked reader
  holds one file's bytes;
- any problem: sends a read-problem result to the writer.

**6.2.4 Processors.** Per (file, bytes):
1. `metadata.read(bytes)`: `Damaged` gives a damaged result.
2. `decoder.decode(bytes, details.orientation, TargetSize.Cover(PreviewSpec.EDGE_PX))`: `Damaged`
   gives a damaged result. The bytes are released (no reference kept) once decode returns.
3. `thumbnails.render(picture)`: `Damaged` gives a damaged result.
4. Result: `ImageRecord(format, file.fingerprint, details, metadata.detailsVersion, Verdict.PHOTO)`,
   the preview JPEG, the decode route, and (only toward the analyzer stage) the picture.

**6.2.5 Analyzer stage.** Runs each analyzer in list order on the same picture. A `Failed` result
or an exception from an analyzer (other than cancellation) adds `analyzerFailures + 1` and the
file goes on. The picture is released before the item is sent to the writer.

**6.2.6 Batch writer.**
- Problem results only update counts.
- Processed results join the current batch. The batch is written when it reaches `batchSize`, or
  when `partBatchAfter` has passed since its first item arrived (measured with coroutine time, so
  tests use virtual time), or when the input closes and the batch is not empty.
- Writing a batch:
  1. `catalogWriter.putImagesAt(items in arrival order)`;
  2. on `Ok(ids)`: `previews.putAll(StoredPreview(ids[i], pathKeys.locationKeyOf(location), fingerprint, jpeg))`
     for every item, in the same order;
  3. counts: `rowsWritten += n`, `previewsWritten += n`, `batches + 1`, progress `written += n`.
- `DiskFull` from either write: the writer stops; the pipeline cancels the other stages and returns
  `StoppedDiskFull(summary so far)`. Batches committed before stay; a catalog batch whose preview
  write found the disk full leaves rows without previews, which the next run's walker sends on
  as `NO_PREVIEW`.

**6.2.7 Bytes bound.** At any moment the number of files whose bytes have been returned by `read`
and not yet released by a processor is at most `settings.maxFilesHeld`
(`readers + processors × (1 + bytesQueuedPerProcessor)`; 17 with the production settings).

**6.2.8 `walkOnly` and `processOnly`.** `walkOnly` runs the walker with its comparison and counts;
nothing is read or written. `processOnly(files)` feeds `files` to readers, processors and the
analyzer stage exactly as `run` does and counts results into a `ProcessSummary`; nothing is
written to any store.

**6.2.9 Progress.** `ProgressSink.update` is called after each change of a count, from whichever
stage's context changed it; implementations must be thread-safe (the harness ignores progress;
F02's panel will throttle).

### 6.3 Decoding

- **Route per format.** JPEG with `scaledJpeg` and `SCALED_JPEG_OFFERED`: decoded at
  `JpegScaleStep.eighths(storedW, storedH, needW, needH)` where `(needW, needH)` is the target
  output size expressed in stored (un-oriented) axes; route `JPEG_SCALED` when k < 8, else
  `JPEG_FULL`. Without scaling: full decode, `JPEG_FULL`. PNG and WebP: `SKIA_FULL`. HEIC with a
  `Cover` target: `heic.decode(bytes, minShortSide = edge)`, route `HEIC_THUMBNAIL` or
  `HEIC_PRIMARY` from the decoder's `source`. HEIC with `FitWithin`: `minShortSide = null`,
  `HEIC_PRIMARY`.
- **Output size.** `Cover(edge)`: as today (short side exactly `edge`). `FitWithin(w, h)`:
  `CoverScaling.fitWithin` of the oriented size. The scaled-decoded picture then goes through the
  existing orient-and-scale step, so orientation is applied once and the output size is exactly
  the same as without scaled decoding.
- **`JpegScaleStep.eighths`** returns the smallest k in 1..8 meeting both minimums; a picture
  already smaller than the minimum gives 8.
- **Damaged** as today; no change for cut-off files.

### 6.4 Rendering and the preview quality

- `render(picture)` = the existing crop-and-encode code at `PreviewSpec.JPEG_QUALITY`;
  `renderAtQuality(picture, q)` the same at `q` (`require(q in 1..100)`). `make(source)` = decode
  (Cover 240) then `render`, then `store.put`; its results are unchanged.
- **Quality fixing procedure** (HLD 6.6). The quality is fixed **before** the owner's gate run, by
  the implementer in step 4c (or 4d), so the branch meets criterion 6 and the owner runs
  `perfReport` once:
  1. run `.\gradlew :app-standard:perfPreChecks -PperfTarget=<folder>` (4.2): the harness's
     scaled-decoding step and quality sweep only, without the 2-core limit (neither is a timing
     against a target: the sweep measures sizes, which don't depend on cores, and the decoding
     check compares two routes on the same machine). The development machine is the build
     machine, so the sizes are the ones the owner's run will see;
  2. set `PreviewSpec.JPEG_QUALITY` to the sweep's "highest quality with an average of at most
     19 KB" and `PictureDecoder.SCALED_JPEG_IN_USE` from the decoding step (2.1, question 3);
  3. put both sections of the output in the implementer's report.

  The owner's `perfReport` run at the gate then confirms both: its stored-preview average is the
  one criterion 6 checks, and its quality section prints the "Set the preview quality constant…"
  line only if the sweep disagrees with the constant in use.
- **Existing tests and the constant.** No existing test asserts the value 80 (`PreviewSpec` is
  used only by `PreviewMaker`). Every new test that needs the preview quality reads
  `PreviewSpec.JPEG_QUALITY`; none writes a literal quality except the `renderAtQuality` tests,
  which pass their own values.

### 6.5 The CLIP embedding run

- `ClipPreprocessing.toInput(picture)`:
  1. scale so the short side is 224 (bilinear, sampling at pixel centres; aspect kept; long side
     rounded to nearest);
  2. crop the centre 224 × 224 (offsets `(w - 224) / 2`, `(h - 224) / 2`, integer division);
  3. per pixel and channel `((v / 255f) - MEAN[c]) / STD[c]`, alpha ignored;
  4. layout `[c][y][x]`, R plane, then G, then B (150,528 floats).
- `ClipModel.imageEmbedding(input)`: `Failed("not open")` when not opened; else one `OnnxTensor` of
  shape `[1, 3, 224, 224]` from the floats, `session.run` with the single input name, the single
  output read as 512 floats, tensors and results closed. ONNX Runtime exceptions give
  `Failed(message)`. `@Synchronized`, like `open` and `close`.
- Session options gain the config entry `session.intra_op.allow_spinning` = `"0"` (HLD 5).
- `ClipImageEmbedder.analyze(picture)`: on the AI context: preprocess, run, `Embedded` gives
  `AnalysisResult.Done` (the vector is dropped), `Failed(reason)` gives `AnalysisResult.Failed(reason)`.

### 6.6 The generated library (C-PerfData)

**6.6.1 Determinism.** Every random choice for file `i` comes from
`kotlin.random.Random(mix(GENERATOR_VERSION, seed, i, aspect))`, where `mix` is a fixed 64-bit
mixing function (SplitMix64 finaliser over the combined values) and `aspect` is a small fixed
constant per decision (kind, undated, placement, camera, date, GPS, orientation, name, picture).
Events use `mix(GENERATOR_VERSION, seed, eventId, aspect)`. Nothing depends on `count` or on the
order of generation.

**6.6.2 The plan of file `i`.**

Kind (`u` from aspect kind):

| `u` | Kind | Picture |
|---|---|---|
| < 0.001 | DAMAGED | `DAMAGED_JPEG` |
| < 0.051 | NON_PHOTO | sub-draw: 40% `ICON_PNG` (256 × 256), 40% `SCREENSHOT_PNG` (1920 × 1080), 20% `GRAPHIC_PNG` (800 × 600) |
| < 0.131 | PHOTO | `HEIC_PHOTO` |
| otherwise | PHOTO | `JPEG_PHOTO` (`photoSize`, default 4000 × 3000) |

Details of a photo:
- undated with probability 0.0105 (about 1% of all files);
- date taken: in an event folder, the event's date plus a draw in [0, 8 h) whole seconds;
  elsewhere uniform over 2006-01-01T00:00:00 to 2025-12-31T23:59:59, whole seconds;
- camera: uniform over `CAMERAS`, in this order: Canon / Canon EOS 80D; Canon / Canon PowerShot
  G7 X; NIKON CORPORATION / NIKON D750; NIKON / COOLPIX P1000; SONY / ILCE-7M3; SONY / DSC-RX100M5;
  FUJIFILM / X-T3; OLYMPUS CORPORATION / E-M10MarkIII; Panasonic / DMC-TZ70; Apple / iPhone 12;
  Apple / iPhone 8; samsung / SM-G991B; Google / Pixel 6; HUAWEI / ELE-L29; Xiaomi / M2101K6G
  (every make and model at most 30 characters);
- JPEG only: GPS with probability 0.6, latitude uniform in [-60, 70], longitude in [-180, 180],
  six decimals; orientation: 1 at 70%, 6 at 15%, 8 at 7%, 3 at 4%, 2, 4, 5 and 7 at 1% each;
- HEIC: no GPS, orientation `NORMAL` (the template's).

Non-photos and damaged files: `PlannedDetails(null, Camera.NOT_RECORDED, NORMAL, null)`.

Placement (folders relative to `library\`; `<n6>` = index zero-padded to 6 digits, `<n7>` to 7):

| Who | Draw | Path |
|---|---|---|
| HEIC photos | all | `iPhone/DCIM/<100 + (i / 1000) % 5>APPLE/IMG_<n6>.HEIC` |
| DAMAGED | all | `Downloads/broken-<i>.jpg` |
| ICON_PNG | all | `Downloads/icons/icon-<i>.png` |
| SCREENSHOT_PNG | all | `Pictures/Screenshots/Screenshot <i>.png` |
| GRAPHIC_PNG | all | `Downloads/graphic-<i>.png` |
| JPEG photos, placement `v` | < 0.10 | `Camera roll/IMG_<n6>.jpg` (the huge folder) |
| | < 0.18 | `Phone backup/DCIM/Camera/IMG_<n6>.jpg` (a chain) |
| | < 0.21 | `Old disk/Backup/Pictures/<year or "Unsorted">/DSC<n6>.JPG` (a chain) |
| | < 0.215 | `Photos/<year or "Unsorted">/.thumbnails/<n6>.jpg`; `.thumbnails` is hidden |
| | otherwise | `Photos/<event year>/<event date yyyy-MM-dd> <event word>/<name>` where the event is `i / 40`, its date is uniform over the 20 years, its word one of Birthday, Holiday, Garden, Wedding, Beach, School play, Christmas, Walk, Visit, Party, Trip, Picnic, and `<name>` is `IMG_<n6>.jpg` (60%) or `P<n7>.jpeg` (40%) |

`<year>` is the photo's date-taken year. Modified time: for a dated photo, its date taken (read
as UTC) plus a draw in [0, 3600] s; for an undated photo, 2015-01-01T00:00Z plus a draw in
[0, 3650) days; for non-photos and damaged files, 2020-01-01T00:00Z plus a draw in [0, 1825) days;
all whole seconds.

**6.6.3 Pictures.**
- JPEG photo: `PhotoTexture.draw(photoSize, pictureSeed)`, encoded by Skia as JPEG quality 90; the
  Exif written with Commons Imaging (lossless rewrite): DateTimeOriginal (omitted when undated),
  Make, Model, Orientation, GPS. No DateTimeDigitized.
- PNGs: flat colours and simple shapes from `pictureSeed` (icons: a rounded square and a glyph-like
  shape; screenshots: a title bar, side bar and rows of grey blocks; graphics: a few large shapes),
  Skia PNG, no Exif.
- Damaged: a JPEG photo made as above, truncated to 60% of its length.
- HEIC: the template's bytes patched with the plan's date, make and model, padding `NUL`.
- `PhotoTexture.draw`: a linear gradient between two seeded colours along a seeded direction; 40
  seeded shapes (ellipses and rotated rectangles, sizes 2% to 40% of the short side, alpha 0.3 to
  0.9); then noise added at three scales (cells of about 1/32 and 1/256 of the short side, upscaled
  with linear filtering, and per pixel), amplitudes about ±40, ±20 and ±10 levels. Target: a 12 MP
  JPEG at quality 90 of about 2 to 4 MB, and a preview at quality 80 of about 12 to 18 KB. The
  amplitudes may be tuned to reach those sizes **before** the template is committed; afterwards, any
  change to the texture means a new template and a new `GENERATOR_VERSION`.

**6.6.4 The HEIC patcher.**
- `locate`: walk the top-level boxes (32-bit size, `size == 1` means a 64-bit size follows,
  `size == 0` means "to the end of the file"); in `meta` (a full box: skip 4 bytes of version and
  flags) find `iinf` and `iloc`, and `idat` if present.
  - `iinf`: version 0 has a 16-bit entry count, else 32-bit; each `infe` of version 2 has a 16-bit
    item ID, version 3 a 32-bit one; then a 16-bit protection index and the 4-character item type.
    The item with type `Exif` is the one wanted (`NotFound("no Exif item")` otherwise).
  - `iloc`: versions 0, 1 and 2; offset, length, base-offset and (versions 1, 2) index sizes from
    the two size bytes; 16-bit item count (versions 0, 1) or 32-bit (version 2); per item its ID,
    the construction method (versions 1, 2), the data reference index, the base offset, the extent
    count and each extent (its index when versions 1, 2 have an index size, then offset and
    length). Construction method 0 maps extents to file offsets (base + offset); method 1 maps them
    into the `idat` payload; method 2 gives `NotFound("unsupported Exif construction")`.
  - The item's bytes, joined in extent order, are a logical sequence: its first 4 bytes are a
    big-endian offset to the TIFF header counted from after those 4 bytes. The TIFF header gives
    the byte order (`II` or `MM`); IFD0's Make (0x010F) and Model (0x0110) and, through the
    ExifIFD pointer (0x8769), DateTimeOriginal (0x9003) are found; each must be ASCII (type 2)
    with its data outside the entry (count > 4), else `NotFound(...)` naming the field.
  - Each field's logical range is mapped to file pieces (`FileSpan`); a field may cross extents.
- `patch`:
  - date: the 19 characters `yyyy:MM:dd HH:mm:ss`, then the field's remaining bytes NUL; undated:
    19 spaces then NUL. `require(dateTimeOriginal.length >= 20)`.
  - make and model: the text's ASCII bytes, then the padding byte (`0x00` for `NUL`, `0x20` for
    `SPACE`) up to `length - 1`, then a final NUL. `require(text.length <= length - 2)`, so every
    variant has at least one padding byte.
  - Only bytes inside the three spans change; the result has the template's length.

**6.6.5 Files in the target.** `target\` holds only: `photopher-perf-library.properties`
(marker), its `.tmp` while being written, `photopher-perf-manifest.tsv`, `library\`, `runs\`.
- Marker keys: `generatorVersion`, `seed`, `count`, `finished` (`true`/`false`), `rounds`
  (`round:share` pairs separated by `;`, share with `.` decimals; empty when none).
- Manifest: UTF-8, a header line, then one line per planned file in index order, tab-separated:
  `relativePath kind format takenAt make model orientation latitude longitude sizeBytes modifiedAtMillis`;
  empty field for a missing value; `takenAt` ISO local date-time; `orientation` the EXIF code;
  `format` the `ImageFormat` name (a damaged file: `JPEG`). Sizes are of the original files.
- Every file is written as `<name>.part` in its folder, its modified time set, then moved to its
  name (atomic move, replacing). So a file with its final name is complete. Hidden folders get
  `dos:hidden` when created.

**6.6.6 The HEIC template** (made once by `:media:makeHeicTemplate`, committed):
- picture: `PhotoTexture.draw(4032, 3024, seed 20261215)` (about 12 MP, 4:3 as phones write);
- encoded through the fixture maker's `HeicWriter` (kvazaar), quality 85, container orientation 1;
  as a grid of 512 × 512 tiles when `Options.grid` is true and the heic-maker libheif offers grid
  encoding (16.9); otherwise one coded image, and `SOURCES.md` says so;
- an embedded thumbnail with bounding box 320 (320 × 240);
- Exif from the fixture maker's `ExifBlock`: Make = `Photopher Template Camera Maker` (31
  characters), Model = `Photopher Template Phone Model.` (31 characters), DateTimeOriginal
  2024-01-01 12:00:00, no DateTimeDigitized, no orientation, no XMP;
- checks printed by the maker, each must pass before committing: the thumbnail's short side is at
  least 240 (read with the heic-maker libheif); `HeicExifPatcher.locate` finds all three fields
  with lengths 20, 32 and 32; `ExifMetadataReader` reads the date, make and model back. Decoding
  with the shipped decoder is proven by `tools:perf-dataset`'s integration tests (11.9), not in the
  maker (it must not load two libheif builds in one process).
- `SOURCES.md` beside it records: made by the project with the fixture maker (ADR 0021), MIT, the
  date, whether it is a grid, the thumbnail size.

**6.6.7 `prepare(request)`.**
1. `TargetGuard.check(target)`; a refusal returns `Refused` and nothing is written.
2. Read the marker.
   - `Found` with the same version, seed and count and `finished = true`: **reuse**, in this order:
     1. **Restore.** Replay the recorded rounds (`MutationPlan.round` for 1..n). Every index that
        any round changed, replaced or deleted is made again from the plan **unconditionally**
        (a changed HEIC keeps its size, so no size check could find it). `restored` = the number of
        distinct indices made here. The marker is rewritten with no rounds.
     2. **Check.** Read the manifest; for every listed file not made in step 1, confirm it exists
        with its manifest size (an attribute read per file through NIO; this is a tool). Missing or
        wrong-size files are made again; `made` counts them.

     So `made` and `restored` never count the same file, and a reuse with no rounds and no damage
     gives `made = 0, restored = 0`.
   - `Found` with another version, seed or count: delete `library\`, the manifest and the marker
     (never `runs\`), then generate.
   - `Found` unfinished, with the same version, seed and count: resume generation.
   - `Missing` (new or empty folder): generate.
   - `Unreadable`: refuse with `HoldsOtherFiles(listOf(MarkerFile.NAME))`.
3. Generate: write the marker with `finished = false`; make every index in `0 until count` whose
   final file does not exist, in parallel (`parallelism` threads); write the manifest (sizes read
   from the files); write the marker with `finished = true`. `log` gets one line per 500 files.
4. Return `Ready` with the manifest.

**6.6.8 `TargetGuard.check(target)`** (absolute and normalised first; comparisons by
`UpperCaseUtf16PathKeys` on Windows, unchanged elsewhere, with separator boundaries, so `D:\perf`
does not contain `D:\perfx`).

**Two forms of the target are checked.** The *given* form, and the *resolved* form: the
`toRealPath()` of the target's deepest existing ancestor (the target itself if it exists), with
the target's remaining, not-yet-existing names appended. The repository root and each OneDrive
folder are compared in their `toRealPath()` form too (when they exist). So a junction, symbolic
link, `subst` drive or 8.3 short name leading into the repository or a OneDrive folder is refused
(the resolved form is unproven until built for `subst` drives and short names, 16.17). Checks 1,
2 and 5 refuse when **either** form matches; checks 3, 4 and 6 use the given form (they read the
same folder either way). In order:
1. target equal to or inside the repository root: `InsideRepository`;
2. target containing the repository root: `ContainsRepository`;
3. target exists and is not a folder: `NotAFolder`;
4. target exists and holds a name outside the allowed set (6.6.5): `HoldsOtherFiles(names)`;
5. target inside the folder named by any of the environment variables `OneDrive`,
   `OneDriveConsumer`, `OneDriveCommercial` (when set): `SyncedFolder("inside <variable>: <path>")`;
6. the target, or any existing ancestor up to the drive root, has `isCloudTag(tag)` or either
   `RECALL_ON_OPEN` or `RECALL_ON_DATA_ACCESS` in its raw attributes:
   `SyncedFolder("<path> is kept in sync with an online service")`. An ancestor whose attributes
   can't be read (`Failed`, `NotSupported`) is passed over.

**Known misses** (named as HLD 7.4 asks; not provable without those clients): Google Drive for
desktop's streamed drive (a separate virtual drive without cloud tags) and a Dropbox install that
doesn't use Windows' cloud files API. The owner picks a plain local folder.

**6.6.9 Mutation (`LibraryMutator.mutate(library, share)` and `--mutate`).**
- Round number = recorded rounds + 1. `MutationPlan.round`:
  - `n = max(4, round(count × share / 100))`, `q = n / 4`;
  - eligible: indices whose plan kind is PHOTO and that no earlier round changed, replaced or
    deleted;
  - seeded shuffle of eligible with `Random(mix(GENERATOR_VERSION, seed, round, MUTATION))`;
    `deleted` = first q, `replaced` = next q, then `restored` = up to q earlier-deleted indices not
    yet restored, oldest round first and ascending within a round; `changed` = the next
    `n - 2q - restored.size` from the shuffle.
- `mutated(file, round, replaced = false)` (changed): same details; `pictureSeed` mixed with the
  round; modified time + `round` days. For HEIC: same date and camera, padding `SPACE` (new bytes,
  same read-back details).
- `mutated(file, round, replaced = true)`: a different date (the original + 400 days + `round`
  days; an undated original gets 2016-06-01T12:00:00 + `round` days); new `pictureSeed`; modified
  time + `round` days. HEIC: the new date patched, padding `NUL`.
- Effects: changed and replaced files are written over (via `.part`); deleted files are deleted;
  restored files are made again exactly from the plan (same bytes and modified time as the
  original). The marker's `rounds` gains `round:share`. The manifest is not changed.
- `--mutate` from the command line first calls `PerfLibraries.existing(request)`: `Found` goes on
  to `LibraryMutator.mutate`; `NotMatching(reason)` prints the reason and `Refused` prints the
  refusal, each exiting with code 2 and writing nothing.

**6.6.10 Command line.** `GeneratorArgsParser`: `--target <dir>` required; `--count <n>` default
10000, 1 to 1,000,000; `--seed <n>` default 1 (a `Long`); `--mutate <share>` optional, a percent
in (0, 50]. Unknown flags, missing values or out-of-range values give `Invalid` with a one-line
message naming the flag. The main prints the result: refusals in plain words (one per `Refusal`
case, naming the path), then "Library ready at <library>: <count> files, <made> made now,
<restored> put back.", and always the size line and "Delete the folder <target> when you are
finished; nothing deletes it automatically."

### 6.7 The 2-core launcher

**6.7.1 `CorePicker.pick(cores)`**:
1. keep cores in group 0;
2. if fewer than 2 remain: `TooFewCores(count)`;
3. top = the cores with the highest `efficiencyClass`; if top has at least 3 cores, drop the one
   with the lowest `logicalMask`; if top (after that) has at least 2, choose its two cores with the
   lowest masks; otherwise choose the two cores with the highest class, ties by lowest mask;
4. `mask` = OR of the chosen cores' `logicalMask`.

**6.7.2 Topology.** `GetLogicalProcessorInformationEx(RelationProcessorCore = 0, buffer, &length)`:
called once with a null buffer to get the length (error 122 expected), then with a buffer of that
size. `parse` walks records by their `Size` field (offset 4); each record: `Relationship` (offset
0) must be 0; `Flags` at 8 (`LTP_PC_SMT = 1` gives `smt`); `EfficiencyClass` at 9; `GroupCount`
at 30 (only the first group mask is read); first `GROUP_AFFINITY` at 32: `Mask` (8 bytes, little
endian) at 32, `Group` (2 bytes) at 40.

**6.7.3 Launching.**
- Java mode: write `<argFileDir>\two-cores-<pid>.args` (created, overwritten) with `ArgFile.lines` of:
  `-XX:ActiveProcessorCount=<count>`, `-Dphotopher.twoCores.mask=<hex>`,
  `-Dphotopher.twoCores.processorName=<name or empty>`, then `javaArgs`. Start
  `cmd /c start "" /b /wait /affinity <hex> "<java>" @"<argfile>"` with `inheritIO()`, wait, return
  its exit code.
- Program mode: `cmd /c start "" /b /wait /affinity <hex> "<program>" <args>`.
- Before starting, print one line: `Starting limited to 2 cores: logical processors <list>
  (mask <hex>)<, hyper-threading off when the chosen cores have no SMT>.`
- Not Windows, topology unreadable, or `TooFewCores`: print why and exit with code 2 without
  starting anything.
- `ArgFile.lines`: every argument in double quotes; inside, `\` becomes `\\` and `"` becomes `\"`.

### 6.8 The perfReport run (C-PerfReport)

**6.8.1 Steps** (one edition per process; order as HLD 4.15):
1. Parse `--target`, `--count`, `--seed` (same rules as the generator) and the optional
   `--pre-checks` flag (6.4: then only steps 1 to 4, 16, 17 and 18 run, and the report holds the
   header, "Preview quality" and "JPEG decoding route"; lines 5 and 7 of the route section are left
   out, having no first scan; `JpegRouteSection.lines` takes a null first-scan time for this). Invalid: print, exit 2.
2. `PerfLibraries.prepare` (parallelism = available processors; in the limited JVM this only
   reuses and restores). `Refused`: print the refusal, exit 2.
3. Run folder: `<target>\runs\<yyyyMMdd-HHmmss>-<standard|ai>\` with `appdata\` inside.
   `AppDirs.of(appdata, System::getProperty)`; null: print "The edition's prepared files were not
   found", exit 3. `NativeLibraryPaths.configure(dirs.nativeDir)`.
4. `ProductionDispatchers.create()`, `workerCounts()`; `RootParts.open(dirs, ProductionOpeners(...))`;
   failure: print the start problem, exit 3. `features = buildFeatures(EditionContext(dirs, dispatchers))`;
   each analyzer's `prepare()`; `Unavailable`: print "The AI model could not be prepared: <reason>",
   exit 3. `files = PlatformFiles.forOs(...)`; `ScanWiring.build(...)`. Scope:
   `ScanScope(listOf(ScanRoot(libraryDir, DriveIdentity("generated-library"))))`.
5. Run conditions (6.8.5), printed at once.
6. Walk alone: `walkOnly(scope)`; wall time and counts.
7. First scan: `run(scope)` under a `ProcessMeter` (heap pools' peaks reset first): wall, process
   CPU, peak heap, peak committed memory; summary.
8. Per format: `processOnly` on `Samples.ofFormat(JPEG)`, then on `Samples.ofFormat(HEIC)`, each
   under a meter (pending files built from manifest paths and fingerprints, reason `NEW`); wall
   and CPU ms per photo; routes (which HEIC path made the previews).
9. Average stored preview: for every manifest PHOTO, its ID from `storedFilesIn` (per folder) and
   `previews.get(id)`; mean JPEG bytes.
10. Previews screenful: close the assembly and `RootParts`; open `RootParts` again and rebuild the
    assembly (cold: SQLite's cache empty, nothing decoded). For the 100 `Samples.screenful` entries:
    `get(id)` and decode each preview to pixels with Skia (`Codec.makeFromData` and `readPixels`),
    sequentially on the IO context; total wall time = cold. Then the same again = warm.
11. Startup safety work: `catalog.quickCheck()` timed; `catalog.compactCopy(<run folder>\compact-copy.db)`
    timed, and its size.
12. Rescan with no changes: `run(scope)`; wall time, summary.
13. `LibraryMutator.mutate(library, 1.0)`; summary.
14. Rescan after the changes: `run(scope)`; wall time, summary (changed files read once: the
    summary's pending counts and reads).
15. Photo open: the first JPEG PHOTO and the first HEIC PHOTO of the manifest: `files.read`,
    `metadata.read`, `decoder.decode(bytes, orientation, FitWithin(1920, 1080))`; one cold run,
    then 5 more; report the cold time and the median.
16. Scaled decoding: in memory, `PhotoTexture.draw(4000, 3000, 1)` and `draw(8000, 6000, 2)`,
    each encoded as JPEG quality 90. For each, decode to `Cover(240)` with a `PictureDecoder` with
    `scaledJpeg = false`, and (when offered) one with `scaledJpeg = true`: one warm-up, then the
    median of 5.
17. Quality sweep: for each of `Samples.forQualitySweep`, read, details, decode at Cover(240) once,
    then `renderAtQuality` for every quality 70..95; mean bytes per quality;
    `QualityChoice.highestWithin(..., 19_000.0)`.
18. Close everything. Report end notes. Write `report.txt` in the run folder, print it. Exit 0.

A `StoppedDiskFull` result of any scan: print "The disk is full: the run stopped at <step>",
write what is measured so far, exit 3.

**6.8.2 Inputs read from the machine.**
- Logical processors seen: `Runtime.availableProcessors()`. Affinity: `ProcessAffinity`. Launcher
  mask and processor name: system properties `photopher.twoCores.mask`,
  `photopher.twoCores.processorName` (else `ProcessorName.read()`).
- Not indexed: `RawAttributeReader` on `library\`: `NOT_CONTENT_INDEXED` set means not indexed;
  unreadable gives null ("unknown").
- Antivirus: run `powershell -NoProfile -NonInteractive -Command "(Get-MpPreference).ExclusionPath"`
  with a 20 s limit. `DefenderExclusions.interpret`: null output, non-zero exit, a timeout, or output
  containing `N/A` (Defender's "must be an administrator" placeholder) gives `UNKNOWN`; else each
  non-blank line is a path, and the target is `EXCLUDED` when one of them is the target or one of
  its ancestors (path keys, separator boundary); otherwise `NOT_EXCLUDED`.
- CPU time: `com.sun.management.OperatingSystemMXBean.getProcessCpuTime()`. Peak heap: the sum
  over heap `MemoryPoolMXBean`s of `peakUsage.used` after `resetPeakUsage()` at the start.
  Committed process memory: `getCommittedVirtualMemorySize()`, sampled every 250 ms, the maximum.

**6.8.3 Targets, estimates and words.** Per-photo values divide by files processed (all kinds:
nothing is classified yet; the report says so).

| Measurement | Against | Words |
|---|---|---|
| First scan, wall ms per file | Target 144 (standard) or 288 (AI); estimate `about(80)` standard, `range(115, 135)` AI | both |
| First scan, process CPU ms per file | Estimate: standard `about(185)`; AI `range(265, 310)` | estimate |
| First scan total, scaled to 50,000 | Target 7,200 s (standard) or 14,400 s (AI) | target, with the worked-out note |
| Peak heap | Target: the edition's heap limit (`heapLimitBytes`) | target |
| Peak committed memory | none (shown) | — |
| JPEG processors alone, CPU ms per photo | `about(150)` (AI: `range(230, 275)`) | estimate |
| HEIC processors alone, CPU ms per photo | `about(500)` (AI: `range(580, 625)`) | estimate |
| Walk alone, total | none at 10,000; scaled to 50,000 beside the rescan | — |
| Rescan, no changes, total scaled to 50,000 | Target 300 s; estimate `range(15, 45)` s | both, with the note |
| Rescan after changes, total scaled to 50,000 | Target 300 s; estimate `range(15, 45)` s plus 0.1 s per changed file read | both, with the note |
| Screenful cold, warm | Target 5,000 ms; estimate `under(100)` ms | both |
| Average stored preview | Target 19,000 bytes | target |
| Photo open JPEG (cold) | Target 10,000 ms; estimate `under(500)` | both |
| Photo open HEIC (cold) | Target 10,000 ms; estimate `under(1500)` | both |
| quickCheck + compactCopy | Estimate `under(1000)` ms at 10,000 | estimate |
| Scaled decoding | 12 MP and 48 MP full and scaled times, the ratio | — |
| 48 MP projection | first-scan JPEG wall ms per photo × (48 MP decode time / 12 MP decode time, with the route in use), against 144 (288 AI) | target |

**6.8.4 The JPEG decoding route section** (`JpegRouteSection`, pure).
- **Projection.** `projected = firstScanWallMsPerFile × t48 / t12`, where `t12` and `t48` are the
  medians of the route in use (scaled when `SCALED_JPEG_IN_USE`, else full). It deliberately treats
  the whole per-file cost as growing with the decode time, so it errs on the slow side.
- **Lines**, in order:
  1. `Scaled JPEG decoding offered by Skiko: yes.` or `... no.`
  2. `12 MP to a preview: full <f12> ms` plus `, scaled <s12> ms` when offered.
  3. `48 MP to a preview: full <f48> ms` plus `, scaled <s48> ms` when offered.
  4. `Scaled decoding in use: yes.` or `no.`
  5. `First scan if every photo were 48 MP: <p> ms per file | target <t> ms | <words>` with
     `Words.againstTarget(t, p)`; values with no decimals.
  6. Only when scaled decoding is in use but `s12 >= f12` or `s48 >= f48`:
     `Scaled decoding is in use but measured slower here: the setting should be checked.`
  7. Only when the words of line 5 are "misses target" or "within target, little margin":
     `Whether another JPEG decoding route is wanted is the owner's decision at this gate.`

**6.8.5 Report layout** (plain text, UTF-8, every line under 110 characters: `ReportText.assemble`
wraps a longer line at the last space before column 110 and indents its continuation by 4 spaces).
Each section after the warnings starts with its title on its own line, preceded by one blank
line. Sections in order:
1. Warnings, only when they apply:
   - `NOT LIMITED TO 2 CORES: these timings do not stand for the reference computer.`
     (when `limitedToTwoCores` is false);
   - `The chosen cores have no hyper-threading: 2 logical processors instead of the reference computer's 4.`
     (when limited and the affinity count is 2).
2. `Run conditions`: one `label: value` line each for edition, logical processors seen, logical
   processors in this process's affinity (or `unknown`), launcher mask (or `none`), CPU workers,
   IO workers, heap limit (MB), Java version, processor (or `unknown`), library seed, file count,
   generator version, scaled JPEG decoding (`offered and used`, `offered, not used`, `not offered`),
   library folder indexed (`no`, `yes`, `unknown`), antivirus real-time scanning of the target
   (`excluded`, `not excluded`, `unknown (reading the exclusion list needs administrator rights)`).
3. One section per measurement, each line `<what>: <value> <unit> | <checked against> | <words>`.
4. `Preview quality`: the table of quality to average bytes; `Preview quality in use: <q>.`;
   `Highest quality with an average of at most 19 KB: <q or "none from 70 to 95">.`; and when they
   differ (including "none"): `The sweep disagrees with the quality in use: set the preview quality constant to <q> and run perfReport again.`
   (with "none", `<q>` reads `a value below 70`).
5. `JPEG decoding route` (6.8.4).
6. `What this run leaves out`, always:
   - `Rescans mark nothing missing yet, so deleted files cost nothing here; that write is small.`
   - `Non-photo images got previews too, because nothing sorts them out yet.`
   - `Damaged files are read again at every rescan, because nothing records them yet.`
   - `"Cold" previews: Photopher's own caches were empty; the operating system's file cache may still hold the file.`
7. `End`: `The folder <target> takes <n.n> GB. It is yours to delete when you are finished; nothing deletes it automatically.`
   (GB = 10^9 bytes, one decimal) and, unless the antivirus check is `EXCLUDED` **and** the library
   is known not to be indexed:
   `For steadier timings, exclude <target> from antivirus real-time scanning and from search indexing.`

### 6.9 The file-opening source rule

**Scope.** Files under `<module>/src/main/` of the shipped modules `core`, `services`, `data`,
`media`, `platform`, `ui`, `ai`, `app-shared`, `app-standard`, `app-ai`, with extension `.kt` or
`.java`. Everything else is out of the rule (still scanned by the other rules).

**`Rules.FILE_OPENING`** (each a regular expression, matched per line):
- `\bFiles\s*\.\s*(newInputStream|newOutputStream|newByteChannel|newBufferedReader|newBufferedWriter|readAllBytes|readAllLines|readString|lines|write|writeString|list|walk|walkFileTree|find|newDirectoryStream|copy)\b`
- `\b(FileInputStream|FileOutputStream|FileReader|FileWriter|RandomAccessFile)\b`
- `\b(FileChannel|AsynchronousFileChannel)\s*\.\s*open\b`
- `\.listFiles\s*\(`
- `\bData\s*\.\s*makeFromFileName\b`
- `\bImageIO\s*\.\s*(read|createImageInputStream)\b`
- `\bImageMetadataReader\s*\.\s*readMetadata\s*\((?!\s*ByteArrayInputStream)`
- `\.createSession\s*\(`
- `\bSystem\s*(\.|::)\s*load(Library)?\b`
- `\bSymbolLookup\s*\.\s*libraryLookup\b`
- `\bJdbcSqliteDriver\s*\(` and `jdbc:sqlite:`
- `\b(CreateFile[AW]?|FindFirstFile(Ex)?[AW]?|FindNextFile[AW]?|ReadFile(Ex)?)\b`

**`Rules.KOTLIN_IO_ON_FILES`**, applied only to a file that imports `java.io.File` or anything
from `kotlin.io.path`, or contains the text `java.io.File` (their receivers are files there; in
other files the same names are stream or collection calls):
- `\.(readBytes|readText|readLines|forEachLine|useLines|reader|bufferedReader|inputStream|outputStream|writeBytes|writeText|appendText|appendBytes|bufferedWriter|printWriter|walk|walkTopDown|walkBottomUp|list|listDirectoryEntries|useDirectoryEntries|forEachDirectoryEntry)\s*\(`

**`ALLOWED_OWNERS`** (prefix → reason), the complete list for F01:

| Prefix | Reason |
|---|---|
| `platform/src/main/kotlin/photopher/platform/files/` | the file gateway itself |
| `data/src/main/` | Photopher's own stores and files in its app data folder |
| `media/src/main/kotlin/photopher/media/heif/LibheifLoader.kt` | loads the bundled native libraries |
| `ai/src/main/kotlin/photopher/ai/clip/ClipModel.kt` | opens the bundled model file |

A new entry is a design decision of the LLD that needs it.

**Coverage.** `SourceSetCoverage` knows the modules: shipped (above), tools (`tools/perf-dataset`,
`tools/perf-report`, `tools/source-rules`, `tools/two-cores`, `tools/photo-texture`) and
`build-logic`; and the set names `main`, `test`, `integrationTest`, `endToEndTest`,
`fixtureMaker`, `perfReport`. A shipped module's `main` gets {NETWORKING, IDS, FILE_OPENING}; every
other known pair gets {NETWORKING, IDS}. An unknown module or set name has no coverage, and the
coverage test fails naming it.

---

## 7. Persistence changes

No table, column, key or constraint changes, so **no development generation is raised** in
`catalog.db` or `previews.db` (HLD 3.6). The runs use their own app data under the target's
`runs\` folder, never `%LOCALAPPDATA%\Photopher\`.

New queries and what each must return:

| Store | Query | Returns |
|---|---|---|
| catalog | stored files of a folder | For drive identity `d` and folder path key `k`: every `image_file` row of the folder with `drive.identity = d` and `folder.path_key = k`: its `id`, `name_key`, `size_bytes`, `modified_at` (`k` is derived from the raw folder path by the catalog's `PathKeyPolicy`, as for `putImageAt`). No row when the folder or drive is unknown. Uses the existing unique indexes. |
| catalog | batch upsert | Uses the existing drive, folder and image upserts inside one transaction per batch; the IDs are read back per item, in order. |
| catalog | `PRAGMA quick_check` | Its rows as text; "ok" alone means `Ok`. |
| catalog | `VACUUM INTO ?` | Writes the compacted copy. |
| previews | fingerprints of a set of IDs | `photo_id`, `size_bytes`, `modified_at` for the given IDs present; asked in chunks of at most 500 IDs. |
| previews | batch upsert | The existing upsert, once per preview, in one transaction. |

`putImagesAt` keeps the disk-full handling of `putImageAt` (the first failure inside the
transaction decides; `SQLITE_FULL` gives `DiskFull` and nothing is changed).

---

## 8. UI

None. F01 adds no user-facing screen, dialog, message or string. The skeleton window is unchanged.

---

## 9. Threading and cancellation

| Piece | Context | Notes |
|---|---|---|
| `LocalFiles` (all three calls) | IO (`withContext(io)`) | FFM listing and NIO reads block an IO thread; not interruptible. `FindClose` always runs. |
| Walker | IO | Its catalog and preview reads switch to IO themselves. |
| Readers | IO, `readers` coroutines | |
| Processors | CPU, `processors` coroutines | Metadata, decoder and render switch to CPU themselves; libheif runs on the caller's CPU thread. |
| Analyzer stage | AI, one coroutine | ONNX Runtime intra-op threads are its own (2, no spinning). |
| Batch writer | IO coordinator | Writes switch to the writer context (one at a time). |
| `ScanPipeline.run` caller | any | Nothing it starts runs on `Dispatchers.Default` directly; only the CPU and AI views of it. |
| `CatalogDb.quickCheck`, `compactCopy` | IO | |
| `ClipModel` | caller's thread (the AI context) | `@Synchronized` |
| Generator | its own fixed pool of `parallelism` threads, under `runBlocking` | Not timed |
| Harness | main thread `runBlocking`; meter sampler on IO | |
| Launcher | plain blocking | |

**Cancellation of `run`.** Cancelling the caller cancels every stage. A native call (listing,
decode, encode, ONNX run) finishes first. A store transaction in progress either commits or rolls
back as a whole; a committed batch stays even when its `withContext` then throws
`CancellationException`. Channels are cancelled, so no stage waits forever. The next `run` finds
what was not committed (6.2.6), so after a second complete run every file has exactly one row
and one preview made for its current fingerprint.

---

## 10. Error cases

| Failure | Where | How it surfaces |
|---|---|---|
| A folder can't be listed (absent, not allowed, failed) | Walker | `foldersNotListed + 1`; the walk goes on. A root that can't be listed: counted; next root. |
| A file read fails | Readers | `readProblems + 1`; no row; the scan goes on. |
| Damaged details, decode or render | Processors | `damaged + 1`; no row. |
| Analyzer failure | Analyzer stage | `analyzerFailures + 1`; the file is still written. |
| Disk full on a batch | Batch writer | `PipelineResult.StoppedDiskFull`; earlier batches kept. |
| Any other exception in a stage (a bug, an unexpected SQLite error) | Pipeline | Propagates out of `run` (the job boundary arrives with the work queue in F02). |
| A relative or un-normalised path given to `list` | C-Files | `IllegalArgumentException` (programming error). |
| `compactCopy` target exists | CatalogDb | `IllegalArgumentException`. |
| `quick_check` hits corruption | CatalogDb | `QuickCheckResult.Problems(listOf(message))`. |
| Target refused | Generator, harness | Refusal printed in plain words, exit code 2, nothing written. |
| `--mutate` without a matching finished library | Generator | Printed reason, exit code 2. |
| Edition files or stores can't be opened, AI model unavailable | Harness | Printed, exit code 3. |
| Not Windows, topology unreadable, too few cores | Launcher | Printed, exit code 2, nothing started. |
| Template lacks a field or has it too short | Patcher | `LocateResult.NotFound(reason)`; the generator stops with that reason (the template is broken; nothing else can fix it). |
| A make or model variant too long for the template's field | Patcher | `IllegalArgumentException` (a programming error: the camera list is fixed). |

---

## 11. Unit and integration test list

Kotlin tests use backtick names exactly as below. Java tests (source rules) put the same text in
`@DisplayName`. "(I)" marks an integration test (`src/integrationTest`); Windows-only integration
tests carry `@EnabledOnOs(OS.WINDOWS)`. Fakes are written by the test author; no test touches a
real user folder.

### 11.1 core

`SupportedFilesTest`
- `takes jpg, jpeg, png, heic, heif and webp names`
- `takes extensions whatever their case`
- `passes by other extensions and names without an extension`
- `uses only the last extension of the name`

`DirEntryTest`
- `the fingerprint is the size and modified time`

### 11.2 platform

`EntryRuleTest`
- `a plain file gives a file entry with its size and time`
- `a folder gives a directory entry`
- `a symbolic link to a file is a link`
- `a symbolic link to a folder is a link`
- `a junction is a link`
- `a cloud-tagged file is an ordinary file`
- `a cloud-tagged folder is an ordinary directory`
- `a file with any other reparse tag is an ordinary file`
- `a folder with any other reparse tag is an ordinary directory`
- `a tag without the reparse-point attribute is ignored`
- `the hidden bit sets the hidden flag`
- `the system bit sets the system flag`
- `the size joins the high and low halves as unsigned numbers`
- `the file time converts to epoch milliseconds, rounded down`
- `a file time before 1970 rounds down as NIO does`
- `dot entries give no entry`

`WindowsFileAttributesTest`
- `every cloud tag variant is a cloud tag`
- `link tags and ordinary tags are not cloud tags`

`WindowsPathsTest`
- `a drive path gets the long-path prefix`
- `a network path gets the UNC long-path prefix`
- `an already prefixed path is kept`
- `a relative path is refused`
- `a path with dot segments is refused`
- `the listing pattern ends with a backslash and a star`
- `a drive root's listing pattern has one backslash`

`FindErrorsTest`
- `file not found on an existing folder is an empty listing`
- `file not found on a missing folder is absent`
- `file not found on a file is a failure saying it is not a folder`
- `path not found is absent`
- `access denied is not allowed`
- `not a directory is a failure saying it is not a folder`
- `any other code is a failure naming the code`

`WindowsListerTest` (I, Windows)
- `lists each entry's size, modified time and hidden and system flags`
- `the listing agrees with the attributes of each path`
- `lists and reads attributes of a file that another program holds open exclusively`
- `lists a folder whose path is longer than 260 characters`
- `an empty folder lists no entries`
- `a missing folder is absent`
- `a file given as a folder is a failure`
- `a folder the user may not list is not allowed`
- `a junction is listed as a link`
- `a symbolic link to a file is listed as a link` (assumption-skipped per 2.1)
- `a symbolic link to a folder is listed as a link` (assumption-skipped per 2.1)
- `a file with a non-link reparse tag is listed as an ordinary file` (assumption-skipped per 2.1)
- `a folder with a non-link reparse tag is listed as an ordinary directory` (assumption-skipped per 2.1)
- `the attributes of a drive root are a directory`
- `each listed entry keeps the raw attribute bits and reparse tag it came from`

`PortableListerTest` (I; runs on Windows too, no junction cases)
- `lists files and folders with their sizes and times`
- `a name starting with a dot is hidden and nothing is system`
- `a symbolic link is listed as a link` (assumption-skipped per 2.1)
- `a missing folder is absent`

`LocalFilesTest` (unit, fake `Lister`, test dispatcher)
- `a listing gives the lister's entries in order without their raw bits`
- `a folder the lister could not list gives the lister's problem unchanged`
- `attributes give the lister's entry`
- `a file larger than the read limit fails as too large to read without being read`
- `every call runs on the IO context`

`LocalFilesReadTest` (I)
- `reading gives the whole file's bytes`
- `reading a missing file is absent`
- `reading a file the user may not read is not allowed`

`WindowsRawAttributesTest` (I, Windows)
- `reads the attribute bits of a hidden folder`
- `reads the not-content-indexed bit`
- `a missing path is absent`

### 11.3 data

`CatalogDbTest` (I, additions)
- `a batch write gives each row's photo ID in order`
- `a batch write updates an existing row in place and keeps its ID`
- `a batch write on a full disk changes nothing`
- `the stored files of a folder give each row's ID, name key and fingerprint`
- `the stored files of a folder are found whatever the case of the folder path given`
- `the stored files of an unknown folder are none`
- `the stored files of a folder on another drive are not included`
- `quick check of a healthy catalog is ok`
- `quick check of a catalog with overwritten pages reports problems`
- `a compact copy opens with the same rows`
- `a compact copy refuses a target that exists`

`ThumbStoreTest` (I, additions)
- `put all writes every preview`
- `put all on a full disk writes none`
- `preview fingerprints give the fingerprint of each stored preview and leave out the others`
- `preview fingerprints work for thousands of IDs`

### 11.4 media

`JpegScaleStepTest`
- `chooses the smallest eighth that still reaches the target on both sides`
- `a picture just at the target is not scaled`
- `a picture smaller than the target decodes at full size`
- `scaled sizes round up as libjpeg-turbo does`

`CoverScalingTest` (additions)
- `fit-within scales a wide picture down to the width`
- `fit-within scales a tall picture down to the height`
- `fit-within never scales up`

`PreviewMakerTest` (additions)
- `render gives a 240 pixel square JPEG from a decoded picture`
- `render stores nothing`
- `a lower quality gives a smaller preview of a textured picture`
- `make stores exactly what render gives for the same decoded picture`
- `a quality outside 1 to 100 is refused`

`DecodingFixturesTest` (I, additions)
- `with scaled decoding every orientation fixture comes out upright with a short side of at least the target`
- `with scaled decoding a preview-sized JPEG decode says it was scaled` (only when offered; else `JPEG_FULL`)
- `without scaled decoding a JPEG decode says it was full`
- `a HEIC with a large enough thumbnail is decoded from the thumbnail`
- `a HEIC without a thumbnail is decoded from the primary image`
- `PNG and WebP say they were decoded in full by Skia`
- `fit-within decodes a JPEG and a HEIC upright inside the box`

`ThumbnailChoiceTest`, `PictureDecoderTest`: existing tests updated for the `route` and `source`
fields; no behaviour change.

### 11.5 services (`ScanPipelineTest` and companions, unit, fakes, test dispatchers)

Pipeline (HLD 7.2's list, made precise for F01):
- `new files go through every stage and each is read once`
- `files whose fingerprint is unchanged and whose preview is there are never read`
- `a file with an unchanged fingerprint but no preview is read once and gets a preview for its fingerprint`
- `a file whose preview was made for another fingerprint is read once and gets a preview for its current fingerprint`
- `a changed file is read once and its row is updated in place under the same ID`
- `a link entry is never entered or read`
- `every file below the root is found, folder by folder, depth first`
- `files with other extensions are passed by and counted`
- `a folder that cannot be listed is counted and the walk goes on`
- `a root that cannot be listed is counted and the next root is walked`
- `the walker asks the catalog and the preview store once per folder`
- `when processors are slow, readers wait and the files whose bytes are held never exceed the bound`
- `one batch writes its catalog rows first, then the previews under the IDs those rows got`
- `a batch is written as soon as it is full`
- `a part batch is written after the time limit`
- `the last part batch is written when the walk ends`
- `damaged bytes give a per-file result and the scan goes on`
- `a file whose details read but whose picture does not decode gets no row`
- `a read problem gives a per-file result and the scan goes on`
- `every row is written as a photo with the reader's details version`
- `the location key of each preview comes from the path key policy`
- `the analyzers get the same decoded picture as the preview`
- `with no analyzers there is no analyzer stage`
- `an analyzer failure is counted and the file is still written`
- `readers run on the IO context, processors on the CPU context and analyzers on the AI context`
- `progress counts files as they are found, before they are processed`
- `a full disk on the catalog write stops the scan and keeps the batches already written`
- `a full disk on the preview write stops the scan and the next run makes the missing previews`
- `cancelling before a batch's catalog transaction keeps earlier batches and a second run finishes the rest`
- `cancelling between the catalog and preview transactions leaves rows the second run gives previews`
- `cancelling after both transactions means the second run reads none of that batch's files`
- `after a cancelled and a second run every file has exactly one row and one preview`
- `a changed file cut between its catalog and preview transactions gets the new preview on the second run`
- `walking alone compares with the stores and reads no file`
- `processing alone reads and processes the given files and writes nothing`
- `the summary counts files by format and by decode route`

`PipelineSettingsTest`
- `the bound on files held is readers plus processors times one more than the queue per processor`

### 11.6 ai

`ClipPreprocessingTest`
- `gives three planes of 224 by 224`
- `a plain picture gives each plane the colour normalised by CLIP's mean and deviation`
- `the planes are red, then green, then blue`
- `a wide picture is cropped to its centre`
- `a tall picture is cropped to its centre`
- `alpha is ignored`

`ClipImageEmbedderTest` (additions)
- `analysing passes the preprocessed picture to the encoder and reports done`
- `analysing before the model is open fails without throwing`
- `an encoder failure becomes a failed analysis`
- `analysis runs on the AI context`

`ClipModelTest` (I, additions)
- `the image encoder gives 512 numbers for a picture`
- `the same picture gives the same numbers`
- `running before opening fails without throwing`

### 11.7 app-shared

`ProductionDispatchersTest` (additions)
- `worker counts give 8 readers and one CPU worker fewer than hardware threads`

`RootPartsTest` (the current `AppRootTest` cases move here with their names; `AppRootTest` keeps
`opens previews with the catalog's identity` and checks that the skeleton is built from the parts)
- `opens previews with the catalog's identity`
- `maps a catalog that won't open to a start problem`
- `maps previews that won't open to a start problem and closes the catalog`
- `maps a missing or unloadable HEIC decoder to a start problem and closes both stores`
- `does not open previews or load libheif when the catalog fails`
- `closes what it opened only once`

`ScanWiringTest` (I, Windows, real stores, natives and decoders, pictures made with Skia in a temp tree)
- `the wired pipeline scans a temp tree into the catalog and the preview store`
- `a second scan of the unchanged tree reads no file`
- `a junction in the tree is not followed`
- `the edition's analyzers run in the wired pipeline`

### 11.8 tools:photo-texture

`PhotoTextureTest`
- `the same seed draws the same pixels`
- `different seeds draw different pixels`
- `the picture has the size asked for`

### 11.9 tools:perf-dataset

`LibraryPlanTest`
- `the same seed and index give the same planned file`
- `a file's plan does not depend on how many files the library has`
- `different seeds give different libraries`
- `every name in a library of 10,000 is unique`
- `the mix of 10,000 files is within half a percentage point of the plan's shares`
- `about one percent of files are undated photos`
- `dates taken fall within the twenty years`
- `all fifteen cameras are used`
- `about sixty percent of JPEG photos record a position`
- `all eight orientations occur among JPEG photos`
- `HEIC photos sit in the phone folders with an upper-case extension`
- `the huge folder holds at least five percent of the files`
- `the phone backup and old disk folders are chains of single folders`
- `some photos sit in hidden folders, and those folders are listed as hidden`
- `event folders hold photos from the same day`
- `modified times are whole seconds and depend only on the file`

`MutationPlanTest`
- `the same seed, round and share give the same round`
- `a round's share is split into changed, replaced and deleted files`
- `the first round restores nothing and changes the rest`
- `a later round restores files deleted earlier, oldest first`
- `files touched in an earlier round are not chosen again`
- `only photos are chosen`
- `a changed file keeps its date and camera and gets new pixels and a new time`
- `a replaced file gets a different date`
- `an undated replaced file gets a date`
- `a changed HEIC keeps its details and changes its padding`

`HeicExifPatcherTest` (synthetic HEIF bytes built by the test)
- `finds the Exif fields through iinf and iloc in mdat`
- `finds the Exif fields in idat`
- `finds fields that cross from one extent into the next`
- `reads item info versions 0 and 1 and entry versions 2 and 3`
- `reads item location versions 0, 1 and 2`
- `reads big-endian and little-endian Exif`
- `a file without an Exif item is not found, with a reason`
- `an unsupported construction method is not found, with a reason`
- `patching writes the date, make and model in place and keeps the length`
- `an undated patch writes spaces where the date was`
- `space padding changes the bytes but not the trimmed text`
- `a variant longer than its field is refused`
- `nothing outside the three fields changes`

`TargetGuardTest` (fake raw attribute reader and environment)
- `a target inside the repository is refused`
- `a target that contains the repository is refused`
- `a folder next to the repository with a longer name is not inside it`
- `a target holding other files is refused and names them`
- `a new or empty folder is accepted`
- `a folder holding only the generator's own files is accepted`
- `a file given as the target is refused`
- `a target inside a OneDrive folder named by the environment is refused`
- `the OneDrive check ignores case`
- `a target under a cloud-tagged folder is refused`
- `a target under a folder with recall attributes is refused`
- `an ancestor whose attributes can't be read is passed over`

`MarkerFileTest`
- `a marker written is read back the same`
- `a missing marker reads as missing`
- `a marker that does not parse reads as unreadable`
- `writing leaves no temporary file behind`

`ManifestFileTest`
- `a manifest written is read back the same, missing values included`

`GeneratorArgsParserTest`
- `the target is required`
- `count and seed have their defaults`
- `a share to mutate must be above 0 and at most 50`
- `a count from 1 to 1,000,000 is accepted`
- `a count of 0 or above 1,000,000 is refused`
- `an unknown flag is refused and named`

`GeneratorMainTest` (temp folders, through `runGenerator` with `photoSize` 64 × 48)
- `mutating a folder with no library exits with code 2 and writes nothing`
- `mutating a library made with another seed exits with code 2 and changes nothing`
- `a refused target exits with code 2`

`PerfLibrariesTest` (temp folders, `photoSize` 64 × 48, count 40)
- `prepares a new library with its marker, manifest and files`
- `a second prepare reuses the library and writes nothing`
- `a reuse with no rounds and no damage counts nothing made and nothing restored`
- `a missing file is made again on reuse`
- `a file of the wrong size is made again on reuse`
- `an interrupted generation picks up where it stopped`
- `a library made with another seed is made again in place and the runs folder is kept`
- `a refused target is left untouched`
- `preparing after a mutation puts every touched file back exactly and clears the rounds`
- `a changed HEIC of the same size is put back on reuse`
- `files put back are counted as restored and not as made`
- `a restored file has its old fingerprint`
- `finding an existing library writes nothing`
- `finding a library made with another count is not matching and says why`
- `hidden folders are made hidden`

`LibraryMutatorTest` (temp folders, `photoSize` 64 × 48, count 40)
- `mutating applies a round and records it in the marker`
- `changed and replaced files get new bytes and times, deleted files are gone`
- `a second round puts back files the first round deleted`
- `mutating leaves the manifest unchanged`

`TargetGuardLinksTest` (I, Windows, real temp folders and a fake repository root)
- `a target reached through a junction into the repository is refused`
- `a target reached through a junction into a OneDrive folder is refused`
- `a target whose missing folders lie under a junction into the repository is refused`

`PerfLibrariesIntegrationTest` (I)
- `generated JPEGs read back their date, make, model and orientation through the metadata reader`
- `generated JPEGs carry their position`  (read with metadata-extractor's GPS directory: the app's reader has no GPS yet)
- `the committed template has its three Exif fields with room for every camera`
- `a patched HEIC copy reads back its date, make and model`
- `an undated HEIC copy reads back no date`
- `a patched HEIC copy decodes with the shipped decoder`
- `the generator refuses a target inside the repository`

### 11.10 tools:two-cores

`CorePickerTest`
- `on a hybrid processor it picks two performance cores and skips the first`
- `with exactly two performance cores it picks both`
- `with one performance core it falls back to the two fastest cores`
- `on an ordinary processor with hyper-threading it picks two cores with four logical processors`
- `without hyper-threading the mask has two logical processors`
- `cores outside the first processor group are ignored`
- `fewer than two cores is too few`

`ProcessorTopologyTest`
- `parses each core's efficiency class, hyper-threading flag and mask from the records`
- `walks records by their size field`

`AffinityMaskTest`
- `the mask is written in upper-case hex without a prefix`
- `counts the logical processors in a mask`

`ArgFileTest`
- `puts each argument in quotes on its own line`
- `doubles backslashes and escapes quotes`

`LauncherArgsTest`
- `reads the Java form`
- `reads the program form`
- `refuses anything else`

`TwoCoreLaunchTest` (I, Windows)
- `reads this machine's cores`
- `a program started limited sees only the chosen logical processors`
- `the launcher returns the program's exit code`

### 11.11 tools:perf-report

`WordsTest`
- `a margin of at least one and a half is within target`
- `a margin from one to one and a half is within target with little margin`
- `a margin below one misses the target`
- `a measured value of zero is within target`
- `at or under the top of the estimate is as estimated`
- `above the estimate says how many times slower, to one decimal`
- `about an amount means a quarter either side`

`ScalingTest`
- `totals scale linearly to 50,000`
- `the worked-out note names the count measured`

`QualityChoiceTest`
- `chooses the highest quality whose average is within the limit`
- `an average exactly at the limit counts`
- `no quality within the limit gives none`

`DefenderExclusionsTest`
- `an exclusion of the target or a folder above it means excluded`
- `other exclusions mean not excluded`
- `the administrator placeholder means unknown`
- `no output or a failed command means unknown`

`RunConditionsTextTest`
- `the header names the edition, processors, workers, heap, Java, processor, library and scanning conditions`
- `a run started without the launcher is flagged as not limited`
- `a run whose affinity has more than four processors is flagged as not limited`
- `a run that sees more than four processors is flagged as not limited`
- `a limited run has no warning`
- `a limited run on two logical processors says there is no hyper-threading`
- `an unreadable antivirus setting says administrator rights are needed`

`SamplesTest`
- `a screenful is the first hundred photos of the folder with the most photos`
- `a format sample takes the first photos of that format in order`
- `the quality sample keeps the library's share of JPEG and HEIC`
- `samples never include non-photos or damaged files`

`JpegRouteSectionTest`
- `the 48 MP projection scales the first scan's time by the full decoding times when scaling is not in use`
- `the 48 MP projection uses the scaled times when scaling is in use`
- `scaled times are shown only when Skiko offers scaled decoding`
- `a projection that misses the target adds the owner's decision sentence`
- `a projection within target with little margin adds the owner's decision sentence`
- `a projection comfortably within target leaves the owner's decision sentence out`
- `scaled decoding in use but measured slower is flagged`
- `without a first scan the projection and the owner's decision sentence are left out`

`ReportTextTest`
- `sections come in order: header, measurements, preview quality, decoding route, what is left out, end`
- `each section starts with its title after a blank line`
- `the left-out section always lists its four notes`
- `the quality section asks for a new constant only when the sweep disagrees with the quality in use`
- `the quality section says when no quality from 70 to 95 is within 19 KB`
- `the end section gives the folder's size in GB and says nothing deletes it`
- `the end section suggests exclusions unless antivirus and indexing are both already off`
- `no assembled line reaches 110 characters`
- `a long line is wrapped at a space with an indented continuation`

`ProcessMeter` has no unit test (5.11).

### 11.12 tools:source-rules (Java, `@DisplayName`)

`RuleMatchersTest` (additions)
- `the file-opening rule matches every listed file API`
- `the file-opening rule ignores existence checks and folder creation`
- `the metadata reader on bytes is not file opening`
- `the metadata reader on a file is file opening`
- `Kotlin file calls are matched in a file that imports java.io.File`
- `Kotlin file calls are matched in a file that imports kotlin.io.path`
- `stream calls in a file without file imports are not matched`
- `only shipped main sources are in the file-opening rule's scope`

`NoFileOpeningOutsideFilesTest`
- `no shipped main source opens a file outside the file gateway and the named owners`
- `every named owner still exists and has a reason`

`SourceSetCoverageTest`
- `every source set in the repository is named in the rules' coverage`
- `shipped main sources get every rule and other source sets get the ID and networking rules`
- `an unknown module or source set has no coverage`

---

## 12. Changes to existing code

| Where | Change |
|---|---|
| `core/.../ports/Ports.kt` | Additions of 5.1; `DecodeResult.Decoded` gains the required `route`; `PhotoAnalyzer.analyze`; `TargetSize.FitWithin`; the `PhotoAnalyzer` KDoc no longer says analysis is to come. |
| `core` | New `photopher.core.files` and `FileSystemPort`. |
| `platform/build.gradle.kts` | `api(project(":core"))`, `coroutines-core`. New `photopher.platform.files` packages. |
| `data/.../Catalog.sq`, `Preview.sq` | New named queries (7); no schema change. |
| `CatalogDb`, `ThumbStore` | New port functions, `quickCheck`, `compactCopy`. |
| `media/.../PictureDecoder.kt` | `scaledJpeg` parameter, `SCALED_JPEG_OFFERED`, `SCALED_JPEG_IN_USE`, `FitWithin`, routes. |
| `media/.../heif/HeicDecoder.kt`, `LibheifDecoder.kt` | `HeicDecodeResult.Decoded.source`. |
| `media/.../CoverScaling.kt` | `fitWithin`. New internal `JpegScaleStep`. |
| `media/.../PreviewMaker.kt` | `render`, `renderAtQuality`; `make` uses `render`. `PreviewSpec.JPEG_QUALITY` stays 80 until the gate (6.4). |
| `media/build.gradle.kts` | `fixtureMakerImplementation(project(":tools:photo-texture"))`; `makeHeicTemplate` task. `HeicWriter.Options.grid`; `MakeHeicTemplate.kt`. |
| `services/build.gradle.kts` | `api(project(":core"))`, `coroutines-core`; the pipeline package. |
| `ai/.../ClipModel.kt` | Implements `ClipImageEncoder`; `imageEmbedding`; the spinning config entry. `ClipImageEmbedder` takes `ClipImageEncoder` and implements `analyze`. New `ClipPreprocessing`, `ClipRunResult`. |
| `app-shared` | `RootParts`, `ScanWiring`, `ScanAssembly`, `WorkerCounts`, `ProductionDispatchers.workerCounts`; `AppRoot` built on `RootParts` (same results, same order of opening and closing); `services`, `media`, `platform` become `api`. |
| Test fakes | `app-shared/src/test/.../skeleton/Fakes.kt` and any other fake of `CatalogWriter`, `CatalogReader`, `ThumbnailStore`, `ThumbnailMaker`, `ImageDecoder`, `PhotoAnalyzer` implement the new members; fakes building `DecodeResult.Decoded` pass a route. |
| `build-logic` `photopher.edition` | The `perfReport` source set (depends on the edition's main output and `:tools:perf-report`), the `perfReport` and `runTwoCores` tasks, `perfPreChecks` (standard edition only), `EditionJvmArgs` used by Compose's `jvmArgs`. New `TwoCoreRunTask`, `PerfRunLock`. |
| `app-standard`, `app-ai` | `src/perfReport/kotlin/.../perf/PerfReportMain.kt`. |
| Root `build.gradle.kts` | Root `perfReport` task. |
| `settings.gradle.kts` | The three new tool modules. |
| `gradle/libs.versions.toml` | Apache Commons Imaging. |
| `tools/perf-dataset/build.gradle.kts` | Replaced: the module's code, dependencies, `generatePerfLibrary`; the template resource and its `SOURCES.md` (the resource folder's `SOURCES.md` excluded from processed resources, as in `app-shared`). |
| `tools/source-rules` | New rule, coverage and tests; its build's scanned inputs unchanged (they already include `tools/*/**`). |
| `.gitignore` | Marker and manifest names. |
| `tools/two-cores/README.md` | New (2.1). |

---

## 13. Open questions

- **Deferred, for the owner at the F01 gate: another JPEG decoding route (HLD HQ-10).** Answered
  with the report's "JPEG decoding route" section. If the owner wants one, it needs an ADR and its
  own design; this LLD adds none.
- **Deferred, for the owner at the F01 gate: other sync clients.** Does the development machine
  run Google Drive for desktop, Dropbox or iCloud? The refusal is proven only for OneDrive and for
  clients that use Windows' cloud files API (6.6.8). The owner choosing a plain local folder
  sidesteps it; the answer only says whether the refusal needs another rule later.

No blocking questions.

---

## 14. Notes for the architect

Points where this LLD settles or departs from the HLD's indicative text, for the next step 4a
(none needs an answer before code is written):

1. **`attributes(path)` on Windows** uses `FindFirstFileExW` on the exact path instead of
   `GetFileAttributesExW` (HLD 2.3 "Attributes of one path"), because the reparse tag is only in
   the find data; drive roots fall back to `GetFileAttributesExW`.
2. **Non-link reparse points** (HLD 7.2's C-Files row): the real-file tests check only the
   listing. On the assumption (16.5) that Windows refuses to open an entry whose third-party tag no
   filter handles, "read as an ordinary file" and "walked as a directory" are covered by unit tests
   only. **Reading and walking real cloud-tagged entries stays unproven through F01**; F02's
   real-folder owner check (HLD 7.5 item 4) is the first real proof. F01 criterion 4 is met for the
   listing only on this point (2.1).
3. **Two new development-only modules**, `tools:two-cores` (the launcher, HLD 5 "Left to the LLD")
   and `tools:photo-texture` (HLD 7.4 "the LLD decides where it lives"), for the HLD 2.1 module
   table. `tools:perf-report` also depends directly on the shipped modules it reaches through
   `app-shared`.
4. **`PhotoAnalyzer.analyze(picture)`** has no photo parameter (HLD 2.4 says `analyze(photo,
   picture)`): analyzers run before the writer gives IDs. The embedding store's feature will add
   the vector to the result.
5. **C-Decoder's path form** is deferred to the photo view (HLD 2.3 says "from the performance
   baseline").
6. **`DecodeResult.Decoded` carries a `route`**, used by the report and tests.
7. **The synced-folder refusal reads raw attributes through a platform `RawAttributeReader`**, not
   through `FileSystemPort`, whose `core` entries carry no tag or recall bits.
8. **Raw bits stay available** (HLD 2.3) as the HLD says: the listers return `ListedEntry` (the
   `DirEntry` plus `RawAttributes`) inside `platform`; `LocalFiles` drops them only at the port. No
   departure; noted because the port itself carries none.
9. **`FileSystemPort`'s shape** departs from HLD 2.3's indicative interface: F01 has `list`,
   `attributes` and `read` only (no `openStream`, no `exists`: nothing in F01 uses them; the feature
   that needs one adds it), and its results are `ListResult` and `FileResult<T>` (`Absent`,
   `NotAllowed`, `Failed`) rather than the HLD's `ReadResult` with `Unreachable` and `Damaged`
   problems: unreachable roots arrive with reachability, and damage is decided by the decoder, not
   the file gateway.
10. **Scaled JPEG decoding** follows HLD 6.5 (offered and shown faster), but "shown faster" is
    measured by the implementer's unlimited pre-check run before the gate (`SCALED_JPEG_IN_USE`),
    and confirmed by the owner's limited run, rather than decided from the owner's run alone.
11. **Criterion 4's "recording fake confirms no open"** is met in two parts: a real test that
    listing and `attributes` succeed on a file held open exclusively (which they couldn't if they
    opened it), and the pipeline's recording fake `FileSystemPort` showing unchanged files are never
    read. There is no recording fake of the system calls themselves.
12. **Preview quality** is fixed by the implementer from an unlimited pre-check sweep (6.4); the
    HLD 6.6 sweep in the owner's run confirms it.

---

## 15. Clarity versus polish

None: F01 has no user-facing part.

---

## 16. Unproven until built: what the implementer tries first

Try these, in this order, before building on them. If one fails, stop and report it (the LLD is
fixed first, process §4), except where a fallback is given.

1. **Skiko 0.156.1 scaled JPEG decoding.** Whether `org.jetbrains.skia.Codec` decodes a JPEG at a
   reduced size: through a scaled-dimensions call if Skiko exposes one, or by `readPixels` into a
   `Bitmap` allocated at a size libjpeg-turbo supports (`ceil(w*k/8)` × `ceil(h*k/8)`). The jar
   contains only `Codec` (no Android codec class). Set `SCALED_JPEG_OFFERED` from the result; the
   rest of the design holds either way.
2. **The FFM lister**: the `WIN32_FIND_DATAW` layout (592 bytes, offsets in 6.1.1),
   `FindFirstFileExW` with `FindExInfoBasic` and `FIND_FIRST_EX_LARGE_FETCH`, the tag in
   `dwReserved0`, `GetLastError` through `Linker.Option.captureCallState`, the `\\?\` and `\\?\UNC\`
   forms; on a real temp folder, including a long path.
3. **`FindFirstFileExW` on an exact path** gives the entry's own data (tag included) without
   following a link; the error codes of a missing folder versus an empty drive root (6.1.1 table).
4. **Listing a file that is held open exclusively** still works.
5. **Setting a third-party reparse tag without administrator rights** (test helper:
   `CreateFileW` with `FILE_FLAG_OPEN_REPARSE_POINT | FILE_FLAG_BACKUP_SEMANTICS`, then
   `DeviceIoControl(FSCTL_SET_REPARSE_POINT)` with a `REPARSE_GUID_DATA_BUFFER`). If refused, the
   tests skip with the stated reason. Also check the **assumption** that Windows then refuses to
   open the tagged file for reading and to list the tagged folder's contents (2.1): if it doesn't,
   add real read and walk tests for these entries instead of relying on unit tests alone.
6. **The 2-core launch**: `cmd /c start "" /b /wait /affinity <hex>` started from a JVM that
   Gradle started: the child has the affinity, its output reaches Gradle's console, its exit code
   comes back; a Java `@argfile` with quoted, escaped Windows paths; HotSpot's processor count
   follows the affinity (it is also passed as `-XX:ActiveProcessorCount`).
7. **`GetLogicalProcessorInformationEx`** record layout (6.7.2) and `EfficiencyClass` (0 on
   non-hybrid processors); `GetProcessAffinityMask`; `RegGetValueW` for `ProcessorNameString`.
8. **Apache Commons Imaging** at its latest release: the lossless Exif rewrite of a Skia JPEG with
   DateTimeOriginal, Make, Model, Orientation and GPS, and that each reads back through
   metadata-extractor (the generator's integration tests).
9. **The heic-maker libheif**: grid encoding (fallback: one coded image, recorded in `SOURCES.md`);
   a thumbnail with box 320 has a short side of at least 240 (fallback: a box of 336); the Exif
   block survives encoding unchanged (long Make and Model, no DateTimeDigitized).
10. **The HEIC box reader on the real template**, and patched fields reading back through
    `ExifMetadataReader` (spaces read as no date; NUL and space padding trimmed).
11. **Gradle**: the `perfReport` source set stays off the edition's checked `runtimeClasspath`
    (the edition contents and bundled-parts checks still pass; the template would trip the
    bundled-parts check if it leaked); a shared build service with `maxParallelUsages = 1`
    serialises the two `perfReport` tasks; `TwoCoreRunTask` gets exactly the edition's classpath,
    JVM options, prepared resources and Skiko folder.
12. **Measurement APIs on Windows**: `getProcessCpuTime` counts native threads (Skia, libheif,
    ONNX Runtime); `getCommittedVirtualMemorySize` reports the committed (private) memory;
    `resetPeakUsage` on heap pools.
13. **`Get-MpPreference`'s exclusion list** as seen by a standard account (expected: the
    administrator placeholder, reported as unknown).
14. **ONNX Runtime 1.32.0**: `SessionOptions.addConfigEntry("session.intra_op.allow_spinning", "0")`
    is accepted; `OnnxTensor.createTensor` from a `FloatBuffer` with shape `[1, 3, 224, 224]`.
15. **Texture determinism**: Skia's raster drawing and JPEG encoding give identical bytes for the
    same seed in two runs on the development machine (the plan's "same seed, same library").
16. **Sync clients other than OneDrive** (6.6.8): which the refusal finds on the development
    machine.
17. **`toRealPath()` on Windows** resolves a junction, a symbolic link, a `subst` drive and an 8.3
    short name to the long path on the real volume (6.6.8). Junctions and links are covered by
    `TargetGuardLinksTest`; check `subst` and short names by hand. If `subst` is not resolved, say
    so in the known misses.
18. **`PRAGMA quick_check` and `VACUUM INTO ?` through SQLDelight's `JdbcSqliteDriver`**: both run
    outside any transaction (`VACUUM` fails inside one), so they must not go through a
    `transaction {}` block, and the driver's connection must be in auto-commit at that moment;
    `VACUUM INTO` takes the target path as a bound parameter; `quick_check`'s rows come back
    through a cursor as text. Fallback: run both on a plain JDBC connection that `CatalogDb` opens
    on its own file through sqlite-jdbc (still inside `data`, an allowed owner), closed after use.
19. **`ProcessMeter`** has no unit test; it is proven at run time (the first `perfPreChecks` or
    `perfReport` run shows plausible CPU, heap and memory figures), together with 12.
