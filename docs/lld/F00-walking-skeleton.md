# F00 Walking skeleton: low-level design

> Inputs: F00 and section 4 of `docs/04-features.md`, `docs/03-hld.md`, `docs/adr/` (0001 to 0021),
> `docs/changes.md` (CHG-01, CHG-02), `CLAUDE.md`. F00 cites no UX items, so nothing from
> `docs/02-ux/` is used. First written with no existing code; revised after step 4c for the
> single-level install folders (ADR 0016 amended again) and the implementer's findings; revised
> again after the step 4c pre-review (the owner's decision on ONNX Runtime's empty `%TEMP%` folder,
> the review's findings and the implementer's deviations judged sound). §16 lists the code changes
> this revision needs.
>
> The "test author before implementer" trial (`docs/process.md` §4) does **not** apply to F00.

## 1. Summary

F00 sets up the whole Gradle build (modules, convention plugins, native libraries, both editions,
both `.msi` installers and the build checks) and proves one path end to end: two sample photos
bundled with the app are read from their bytes, written to `catalog.db`, turned into 240 × 240
previews stored in `previews.db`, and shown in a temporary window from what is read back. The AI
edition also bundles ONNX Runtime and the CLIP image encoder and opens it at start, unused.

## 2. Decisions on the questions given to this LLD

| Question | Decision |
|---|---|
| **F00 deferred question 1** (sample photos, fixtures, HEIC template) | **Made by the project**, never found. A dev-only **fixture maker** (§11) draws known pictures with Skia, writes JPEG/PNG/WebP with Skia's encoders and a hand-written Exif block, and writes HEIC through **libheif's encoding API with the kvazaar encoder plugin** (ADR 0021), from a second, dev-only vcpkg build with its own manifest, triplet and cache, never bundled. x265 is only a fallback that needs the owner's approval (§17, B1). Output files are committed with a `SOURCES.md` beside them (made by the project, MIT). The two skeleton samples are made the same way and are on C-Licences' curated list. F01's HEIC template is made with the same maker; F01's LLD sets its parameters (HLD 7.4 conditions). |
| **F00 deferred question 2** (reset vs migrate) | Settled by ADR 0020 / HLD 3.6; implemented in §6.7 and §7: each store has a `store_meta` row with its development generation; `catalog.db` also records a random **catalog identity**, and `previews.db` records the catalog identity it was filled for. A file with another generation (or none), or previews filled for another catalog, is replaced by an empty one on open. Catalog generation **1**, previews generation **1**. |
| **HQ-08** (where the CLIP model comes from; retired in HLD 11, answer stands) | **Exported on the development machine** from OpenAI's published CLIP ViT-B/32 weights (MIT, ADR 0015) by the one-off Python step of ADR 0021 in `tools/clip-export/` (§12): fp32 ONNX export of the image encoder, then ONNX Runtime dynamic int8 quantisation of `MatMul` and `Gemm` only. The result lives in the local build cache outside the build folders and is **pinned by SHA-256** in `licences/bundled-parts.json`; the build fails if it is missing or differs. F00 bundles only the **image** encoder (the F00 scope); the text encoder joins with search. |
| **HQ-09** (does the AI edition load ONNX Runtime early; retired in HLD 11, answer stands) | **Yes** (HLD 4.14). `app-ai`'s `main` only passes its `PhotoAnalyzer` (C-Embedder, partial) in `EditionFeatures`; C-Root launches its `prepare()` on the AI context from its launch path (§6.1 step 9), never on the UI thread. `prepare()` opens an ONNX Runtime session on the image encoder, held unused until shutdown. Criterion 5 stays in F00 (ONNX Runtime visibly loads from `natives\`). |

Other decisions made inside this LLD's remit (listed so the owner can see them):

1. **Date taken** is EXIF `DateTimeOriginal`, else `DateTimeDigitized`, read as recorded (no time
   zone). IFD0 `DateTime` (changed by editors) and XMP dates are **not** read. An all-zero, blank
   or invalid value is "no date".
2. **Pixel size** is nullable in the domain and the catalog (`width`, `height` nullable, as HLD 3.2
   now says): a file whose header does not record it is not damaged for that alone.
3. **Transparent areas** of PNG/WebP become white in a preview (JPEG has no alpha).
4. **Small pictures are upscaled** so every preview is exactly 240 × 240.
5. **Damage is decided deterministically**: a JPEG, PNG or WebP whose structure ends early is
   `Damaged` even if Skia could paint part of it (§6.4).
6. **HEIC decoding uses one libheif thread per decode** (`heif_context_set_max_decoding_threads(ctx, 1)`),
   because parallelism comes from the CPU context's workers (HLD 5). F01 times it and may revisit.
7. **Native libraries built by vcpkg link the C runtime statically** (custom triplet), so
   `heif.dll` and `libde265.dll` need no Visual C++ redistributable on a clean computer.
8. **The launcher adds `-XX:-UsePerfData`**, so the JVM writes no `hsperfdata` folder to
   `%TEMP%` (criterion 5 watches `%TEMP%`).
9. **Start-up problems show in the window**, not on a console the installed app doesn't have.
10. **The fixture maker has no unit tests of its own**: its products are committed, and the media
    integration tests check every recorded detail and pixel they promise (§11.4).
11. **End-to-end tests use the shipped layout**: their `compose.application.resources.dir` is a
    merged copy of the edition's prepared bundled files, so `AppDirs` resolves `natives` and
    `models` exactly as in the installed app; `AppDirs` has no test-only overrides (§4.6).
12. **The `ImageDecoder` port is in `core` from F00** (HLD 2.4, ADR 0009): C-Decoder implements it
    and C-ThumbMaker depends on the port; its picture type is library-free (§5.1).

## 3. HLD sections the implementer reads

`03-hld.md`: **2.1** (modules), **2.3** rows for C-Domain, C-AppDirs, C-CatalogDb, C-ThumbStore,
C-Metadata, C-Decoder, C-Heif, C-ThumbMaker, C-Strings, C-ClipModel, C-Embedder, C-Root, C-Build,
C-Licences, C-SourceRules, C-Skeleton; **2.4** (ports); **3.1**; **3.2** (entities and the
identity and path key rules); **3.6**; **4.14**; **5** (threading); **6.1** (first bullet only);
**6.6** (first list); **6.7**; **6.12**; **6.13** (including "Install folders"); **7.1**; **7.2**
rows for C-CatalogDb, C-ThumbStore, C-Metadata to C-ThumbMaker, Source rules; **7.4** (fixture
table and "Where committed images come from"); **7.5** check 10; **7.6** (including
"Development-only tools"). ADR 0021 (development-only tools).

## 4. Build

### 4.1 Repository layout

```
settings.gradle.kts            build.gradle.kts (root)      gradle.properties
gradle/libs.versions.toml      gradle/wrapper/…             gradle/gradle-daemon-jvm.properties
build-logic/                   (included build: convention plugins, build checks, their tests)
licences/                      allowed-spdx.txt, licence-normalizer.json, bundled-parts.json
native/vcpkg/                  vcpkg.json, vcpkg-configuration.json, triplets/x64-windows-photopher.cmake,
                               ports/libheif/ (overlay port, only if needed: §4.4)
native/heic-maker/             vcpkg.json, vcpkg-configuration.json (dev-only, libheif with kvazaar),
                               triplets/x64-windows-photopher-maker.cmake, ports/ (overlay port if needed)
core/ services/ data/ media/ platform/ ui/ ai/
app-shared/ app-standard/ app-ai/
tools/perf-dataset/ tools/source-rules/
tools/clip-export/             README.md, requirements.txt, export_image_encoder.py (not a Gradle module)
.gitignore                     .gitattributes
```

`.gitignore` ignores `build/` everywhere but un-ignores `build-logic/src/**/build/`: the
build-logic classes live in the package `photopher.build`, whose source folder is named `build`
and must be committed. `.gitattributes` stores text with LF (`* text=auto eol=lf`; `*.bat`, `*.cmd`
CRLF) and marks images, models and jars `binary`, with **upper-case patterns too** (`*.JPG`,
`*.JPEG`, `*.PNG`, `*.HEIC`, `*.WEBP`): attribute patterns are case-sensitive and the fixtures have
upper-case extensions on purpose (§11.3).

`settings.gradle.kts`: `pluginManagement { includeBuild("build-logic"); repositories {
gradlePluginPortal(); mavenCentral(); google() } }`; `dependencyResolutionManagement {
repositoriesMode = FAIL_ON_PROJECT_REPOS; repositories { mavenCentral(); google() } }`;
`rootProject.name = "photopher"`; `include` the twelve modules of HLD 2.1. Every project has
`group = "photopher"`. Root package of all code: `photopher`.

`services`, `tools:perf-dataset` hold no code in F00 (build file only). `platform` and `ui` hold
only what §5 lists.

### 4.2 Versions

Pin exact versions in `gradle/libs.versions.toml` (and the Gradle wrapper, the vcpkg baseline and
`tools/clip-export/requirements.txt`): the latest stable release at implementation time that meets
the constraint below. Record the chosen versions in the implementer's report.

| Part | Constraint |
|---|---|
| Gradle (wrapper) | 9.1 or later (runs on JDK 25). `gradle-daemon-jvm.properties`: `toolchainVersion=25` |
| JDK | 25 (toolchain for every module, Java and Kotlin; Compose packaging `javaHome` = that toolchain) |
| Kotlin + Compose compiler plugin | a release whose `JvmTarget` includes `JVM_25` (2.2.20 or later); same version for both |
| Compose Multiplatform (plugin + libs) | latest stable compatible with the Kotlin above; resources in `kotlin("jvm")` modules |
| Skiko | exactly the version the pinned Compose release depends on (one Skiko version on every classpath); enforced by `checkSkikoVersion` (below) |
| kotlinx-coroutines (core, swing, test) | latest 1.10.x or later |
| SQLDelight (plugin, `sqlite-driver`, `sqlite-3-38-dialect`) | 2.1 or later |
| sqlite-jdbc | latest 3.x |
| metadata-extractor | 2.19 or later (HEIF support) |
| ONNX Runtime Java (`com.microsoft.onnxruntime:onnxruntime`, CPU) | latest stable; the Python `onnxruntime` used for quantising is the same minor version |
| JUnit (`org.junit:junit-bom`), MockK | latest stable (the JUnit BOM is the 6.x line at the time of writing; JUnit 6 keeps the Jupiter API and the JUnit Platform) |
| kotlin-test-junit5 | the Kotlin version; it runs on the JUnit Platform under the JUnit BOM (the artifact's name says JUnit 5, but it only needs the Jupiter API, which JUnit 6 keeps). `junit-jupiter` and `junit-platform-launcher` take their versions from the BOM |
| gradle-license-report (`com.github.jk1.dependency-license-report`) | latest release supporting the pinned Gradle |
| libheif / libde265 (vcpkg overrides) | libheif 1.19 or later; libde265 latest in the baseline |
| jextract | the build for JDK 25 |

**How one Skiko version is enforced.** The catalog pins `skiko` on its own (it is used directly by
`media`, `app-shared` and the end-to-end Skiko extraction), so a Compose upgrade that changes
Compose's Skiko would otherwise go unnoticed: Gradle would silently pick the higher version. Each
edition's `check` therefore runs **`checkSkikoVersion`** (registered by `photopher.edition-checks`,
§4.3; rule in §5.9). The edition plugin collects, from
`runtimeClasspath.incoming.resolutionResult.allDependencies`, every `ResolvedDependencyResult`
whose requested selector is a `ModuleComponentSelector` in group `org.jetbrains.skiko`, as a
`SkikoRequest(requestedBy = from.id.displayName, module = "<group>:<name>", requestedVersion =
selector.version, selectedVersion = selected.moduleVersion.version)`, and sets the pinned version
from `libs.findVersion("skiko")`. The build fails when any request or selection differs from the
pin; the message lists `requestedBy → module:requestedVersion (selected selectedVersion)` for each.
Upgrading Compose therefore means setting the catalog's `skiko` to the version Compose asks for.
The test and fixture-maker classpaths of `media` take Skiko only from the catalog, so the
editions' runtime classpaths are the only place a second version can come from.

### 4.3 Convention plugins (`build-logic`)

Kotlin DSL precompiled script plugins plus a few Kotlin classes for the checks (package
`photopher.build`). `build-logic` has its own `src/test` (JUnit Jupiter under the JUnit BOM, plus
Gradle TestKit) for the check logic and wiring (§13.8).

| Plugin id | Applied by | Does |
|---|---|---|
| `photopher.kotlin-jvm` | every module except `tools:source-rules` (which applies `java` + JUnit only) | `kotlin("jvm")`, `jvmToolchain(25)`; test dependencies (`platform(junit-bom)`, `junit-jupiter`, kotlin-test-junit5, MockK, coroutines-test; `junit-platform-launcher` as `testRuntimeOnly`); `useJUnitPlatform()`; an `integrationTest` JVM test suite (`src/integrationTest`) wired into `check` and run after `test`; on every `Test` task: `--enable-native-access=ALL-UNNAMED`, system properties `org.sqlite.lib.path`/`org.sqlite.lib.name` pointing at `rootProject/build/natives/standard`, and `photopher.nativeDir` = the same folder, with a `dependsOn(":prepareNativesStandard")` |
| `photopher.compose` | `ui`, `app-shared` | Compose plugin and Compose compiler plugin |
| `photopher.natives` | root project | the native library tasks (§4.4) |
| `photopher.edition` | `app-standard`, `app-ai` | applies `photopher.kotlin-jvm`, `photopher.edition-checks`, `photopher.compose` and gradle-license-report; Compose application config, bundled files, the licence report, `endToEndTest` suite (§4.6); points the `editionChecks` extension at the real build (report file, `build/bundled-files`, runtime classpath and its resolution result, pinned Skiko version) |
| `photopher.edition-checks` | `photopher.edition`; and **directly** by the TestKit fixture projects (§13.8) | the `editionChecks` extension (`EditionChecksExtension`: edition, parts, allowed-SPDX and normaliser files with conventions under the root `licences/`, licence report file, bundled files folder, own classpath, runtime classpath, classpath project paths and artifact groups, Skiko requests and pinned Skiko version, notice file) and the check tasks of §4.7 attached to `check` (`checkEditionContents` only when the edition is `standard`). Split from `photopher.edition` so a fixture can exercise one check with tiny inputs and no Compose application, licence report or natives |
| `photopher.project-licence` | root project | `checkProjectLicence` (§4.7) |

Root `build.gradle.kts` applies `base`, `photopher.natives`, `photopher.project-licence`, and:
- `check` depends on every subproject's `check` (by task path), on `checkProjectLicence`, and on
  `gradle.includedBuild("build-logic").task(":test")`, so the build-logic tests run in root `check`;
- `build` depends on every subproject's `build`;
- `packageInstallers` depends on `:app-standard:packageMsi` and `:app-ai:packageMsi`.

**One command builds both editions:** `.\gradlew build` (each edition's `assemble` depends on
Compose's `createDistributable`). **One command builds the installers:** `.\gradlew packageInstallers`.
Run from Gradle: `.\gradlew :app-standard:run`, `.\gradlew :app-ai:run`.

`gradle.properties`: `org.gradle.jvmargs=-Xmx2g`, `kotlin.code.style=official`. A Gradle property
`photopher.buildCache` (default `${user.home}/.photopher-build`) is the local cache root for
natives and the model. **Caution:** vcpkg and the Visual C++ tools fail on paths with spaces or
non-ASCII characters; if the user folder has either, set `photopher.buildCache` (in the user's
`~/.gradle/gradle.properties`) to a plain path such as `C:\photopher-build`. The natives tasks
fail with that advice when the cache path contains a space or a non-ASCII character.

### 4.4 Native libraries (`photopher.natives`, root project)

**Shipped decode-only build** (`native/vcpkg/`):
- `vcpkg.json`: `libheif` with `"default-features": false` and only the feature `libde265` (the
  pinned port's libde265 decoder; its `hevc` feature is the x265 **encoder** and must stay off),
  plus `libde265` as an explicit dependency; `builtin-baseline` pinned; `overrides` pin libheif
  and libde265.
- `triplets/x64-windows-photopher.cmake`: `VCPKG_TARGET_ARCHITECTURE x64`,
  `VCPKG_LIBRARY_LINKAGE dynamic`, `VCPKG_CRT_LINKAGE static`; and for `PORT STREQUAL "libheif"`
  append to `VCPKG_CMAKE_CONFIGURE_OPTIONS`: `-DENABLE_PLUGIN_LOADING=OFF`, `-DWITH_X265=OFF`,
  `-DWITH_KVAZAAR=OFF`, `-DWITH_EXAMPLES=OFF`, and every other encoder or plugin option `OFF`
  that the pinned port exposes.
- **How decode-only is made sure of.** Before the first build the implementer runs
  `vcpkg install --dry-run` with this manifest: the plan must list only libheif, libde265 and
  vcpkg's own build helpers, no `x265`, `kvazaar` or other codec. If the pinned port's decoder
  feature pulls in an encoder, or the port overrides the triplet's `-D` options, the repository gets
  an **overlay port** `native/vcpkg/ports/libheif/` (a copy of the pinned port with the encoder
  dependencies and options removed, passed with `--overlay-ports`), not a different feature set.
  Two checks then prove it on every build: libraries link dynamically, so any encoder would arrive
  as its own DLL and `checkNativeFileSet` fails on it; and `LibheifBuildTest` (§13.3) fails if the
  bundled libheif reports an HEVC encoder.

Tasks:

| Task | Does |
|---|---|
| `buildHeifNatives` | Runs `%VCPKG_ROOT%\vcpkg.exe install --x-manifest-root=native/vcpkg --overlay-triplets=native/vcpkg/triplets --triplet=x64-windows-photopher --x-install-root=<cache>/natives/<key>/installed`. `<key>` = SHA-256 (hex, first 16 chars) of `vcpkg.json` + `vcpkg-configuration.json` + the triplet file. Up to date when `<cache>/natives/<key>/installed/x64-windows-photopher/bin/heif.dll` exists. Fails with "vcpkg not found: install vcpkg and set VCPKG_ROOT" when `VCPKG_ROOT` is unset or has no `vcpkg.exe`. Never under `build/`, so `clean` keeps it. |
| `prepareNativesStandard` | `Sync` into `build/natives/standard/`: `sqlitejdbc.dll` (from the pinned sqlite-jdbc jar, entry `org/sqlite/native/Windows/x86_64/sqlitejdbc.dll`, flattened) and **every** `*.dll` in the vcpkg `bin` (expected: `heif.dll`, `libde265.dll`). Deliberately not a fixed pair: an encoder, codec or helper DLL (for example a `sharpyuv` DLL) that creeps into the vcpkg build is copied too, so `checkNativeFileSet` fails on it instead of it being filtered out silently. Finalized by `prepareNativeLicences`. |
| `prepareNativeLicences` | `Sync` into `build/natives-licences/`: the vcpkg `share/libheif/copyright` and `share/libde265/copyright` as `libheif-COPYING.txt` and `libde265-COPYING.txt` (input to each edition's `prepareBundledFiles`). |
| `prepareNativesAi` | `Sync` into `build/natives/ai/`: everything in the standard set plus every file in the pinned ONNX Runtime jar's `ai/onnxruntime/native/win-x64/` (expected `onnxruntime.dll`, `onnxruntime4j_jni.dll`, `onnxruntime_providers_shared.dll`; see "Curated native lists" below for why the third ships). |
| `prepareModel` | Verifies `<cache>/models/clip-vit-b32-image-int8.onnx` exists and its SHA-256 equals the pin in `licences/bundled-parts.json`; fails otherwise with "CLIP image encoder missing or changed: see tools/clip-export/README.md". Output: the cached file (no copy). |
| `buildHeicMakerNatives` | As `buildHeifNatives` for `native/heic-maker/`, with **its own triplet** `x64-windows-photopher-maker` (`--overlay-triplets=native/heic-maker/triplets`), into `<cache>/heic-maker/<key>/` (key over the maker's manifest, configuration and triplet). Used only by `:media:makeFixtures`; nothing else depends on it, and no shipped module, shipped test or `natives\` folder reads that cache. |

**Dev-only maker build** (`native/heic-maker/`, ADR 0021):
- `vcpkg.json`: libheif with its libde265 decoder and the **kvazaar** encoder (`kvazaar`
  BSD-3-Clause); same baseline as the shipped manifest. If the pinned libheif port has no kvazaar
  feature, `native/heic-maker/ports/libheif/` is an overlay port (the pinned port with
  `-DWITH_KVAZAAR=ON` and a `kvazaar` dependency added), passed with `--overlay-ports`.
- `triplets/x64-windows-photopher-maker.cmake`: the same three linkage lines as the shipped
  triplet; for `PORT STREQUAL "libheif"`: `-DWITH_KVAZAAR=ON`, `-DWITH_X265=OFF`,
  `-DENABLE_PLUGIN_LOADING=OFF` (kvazaar built in, no plugin search), `-DWITH_EXAMPLES=OFF`.
- **x265 fallback**: only if kvazaar can't be built here, or its files don't decode with the
  shipped libheif and libde265, **and** the owner has approved x265 (ADR 0021, §17 B1). Until then
  the implementer stops and reports instead of switching.

The jar files come from detached configurations resolving the catalog's sqlite-jdbc and onnxruntime
coordinates, so the DLLs always match the jars on the classpath.

**Curated native lists** (exact names; the native file set check compares with them):
`licences/bundled-parts.json` entries with `"path": "natives/<file>"` and their `editions`.
Expected: standard `sqlitejdbc.dll`, `heif.dll`, `libde265.dll`; AI adds the three ONNX Runtime
files `onnxruntime.dll`, `onnxruntime4j_jni.dll` and `onnxruntime_providers_shared.dll`.
If vcpkg or the jar produces a different set (for example a `sharpyuv` DLL), the implementer
does **not** extend the list: it is a question back to this LLD.

**Why `onnxruntime_providers_shared.dll` ships although the CPU provider never loads it.** It is
in the same jar folder as the other two and is part of ONNX Runtime (MIT, same version). ONNX
Runtime's Java loader looks for it at start: when `onnxruntime.native.path` holds it, nothing more
happens; when it doesn't, the loader **unpacks it from the jar into a temporary folder** under
`%TEMP%` (the jar is on the AI edition's classpath either way, so leaving the file out of
`natives\` does not remove it). Bundling it is what keeps the AI edition from writing native code
to `%TEMP%` (ADR 0016, criterion 5): the loader still creates its one temporary folder at start,
but it stays empty (§14 step 3, accepted by the owner). It also keeps `prepareNativesAi` a plain copy of the jar's
folder with no exclusion list to maintain. Cost: one small DLL in the AI edition only.

**jextract** (in `media`): task `generateHeifBindings` (`Exec`, depends on `:buildHeifNatives`)
runs `%JEXTRACT_HOME%\bin\jextract.bat` (fails with "jextract for JDK 25 not found: set
JEXTRACT_HOME" when missing) with `--output build/generated/jextract --target-package
photopher.media.heif.bindings --header-class-name Libheif -I <installed>/include`, no `--library`
option (symbols are found through `SymbolLookup.loaderLookup()` after `System.load`, §6.5), and
only these:
- `--include-function`: `heif_init`, `heif_context_alloc`, `heif_context_free`,
  `heif_context_set_max_decoding_threads`, `heif_context_read_from_memory_without_copy`,
  `heif_context_get_primary_image_handle`, `heif_image_handle_release`,
  `heif_image_handle_get_number_of_thumbnails`, `heif_image_handle_get_list_of_thumbnail_IDs`,
  `heif_image_handle_get_thumbnail`, `heif_image_handle_get_width`, `heif_image_handle_get_height`,
  `heif_decode_image`, `heif_image_get_primary_width`, `heif_image_get_primary_height`,
  `heif_image_get_plane_readonly2` (the pinned version's non-deprecated form of
  `heif_image_get_plane_readonly`), `heif_image_release`, `heif_have_decoder_for_format`,
  `heif_have_encoder_for_format`, `heif_get_encoder_descriptors` (used only by
  `LibheifBuildTest`, §13.3);
- `--include-struct heif_error`;
- `--include-constant`: `heif_error_Ok`, `heif_colorspace_RGB`, `heif_chroma_interleaved_RGBA`,
  `heif_channel_interleaved`, `heif_compression_HEVC`.

The generated Java folder is added to `media`'s `main` Java sources; `compileJava` and
`compileKotlin` depend on the task. Generated code is not first-party (HLD 7.2) and lives under
`build/`.

### 4.5 Module dependencies (F00)

| Module | Depends on |
|---|---|
| `core` | stdlib, `kotlinx-coroutines-core` |
| `platform` | `core` |
| `data` | `core`, SQLDelight `sqlite-driver`, sqlite-jdbc, coroutines; SQLDelight plugin (§7) |
| `media` | `core`, metadata-extractor, `skiko-awt`, coroutines; tests add `skiko-awt-runtime-windows-x64` |
| `ui` | `core`, `services`, Compose `runtime`, `foundation`, `components-resources` |
| `ai` | `core`, onnxruntime, coroutines |
| `app-shared` | `core` (api), `data` (api: editions build `EditionFeatures` from `EditionContext`, which holds `AppDirs`), `services`, `media`, `platform`, `ui`, `org.jetbrains.compose.desktop:desktop` (catalog `compose-desktop`), `components-resources`, `kotlinx-coroutines-swing`, and `skiko-awt-runtime-windows-x64` (catalog) |
| `app-standard` | `app-shared` |
| `app-ai` | `app-shared`, `ai` |
| `tools:source-rules` | JUnit only |

**Compose's desktop artifact.** `app-shared` uses the plain coordinates
`org.jetbrains.compose.desktop:desktop` plus the Skiko runtime artifact named explicitly, not the
Compose plugin's `compose.desktop.currentOs` shortcut, which the pinned Compose plugin deprecates.
The explicit `skiko-awt-runtime-windows-x64` **pins the app to Windows x64** (the only platform built
so far). When macOS or Linux builds are added, the runtime artifact must be
chosen per target platform (for example one edition build per OS, each with its own
`skiko-awt-runtime-<os>-<arch>`); that is the job of the feature that adds the platform, together
with its natives.

The `fixtureMaker` source set of `media` (§11.2) and its natives are on no shipped module's runtime
classpath and in no `natives\` folder; `checkEditionContents` and `checkNativeFileSet` would show
them if they leaked.

`ui` configures `compose.resources { publicResClass = true; packageOfResClass = "photopher.ui.strings" }`.
No module imports `androidx.compose.material*` (Foundation only, ADR 0013).

### 4.6 Editions and installers (`photopher.edition`)

Extension `photopherEdition { edition = "standard" | "ai"; packageName; upgradeUuid; maxHeap;
installFolder }`. Every property is required. `installFolder` has no default (HLD 6.13: both
editions set it, so neither relies on jpackage's package-name default); the plugin reads it with
`.get()`, so an edition that leaves it unset fails at configuration, and it passes the value
through `InstallFolderName.require` (§5.9), which fails the build when the name is blank or
contains `\` or `/`.

| | `app-standard` | `app-ai` |
|---|---|---|
| `mainClass` | `photopher.app.standard.MainKt` | `photopher.app.ai.MainKt` |
| `packageName` | `Photopher` | `Photopher with AI` |
| `upgradeUuid` | `6f1c2a4e-8d3b-4f7a-9c55-2e8b1d4a7f30` | `b2d94e17-3a6c-4c18-8f0e-71a5c9e3d264` |
| `jvmArgs` | `-Xmx1g`, `--enable-native-access=ALL-UNNAMED`, `-XX:-UsePerfData` | `-Xmx2g`, the same two others |
| natives | `build/natives/standard` | `build/natives/ai` |
| models | — | the verified cached image encoder |
| `installFolder` (jpackage's install directory; for a per-user install a single folder name directly under `%LOCALAPPDATA%`) | `Photopher App` | `Photopher with AI` |

Common configuration:
- `nativeDistributions { targetFormats(TargetFormat.Msi); packageVersion = "0.1.0";
  appResourcesRootDir.set(<prepareBundledFiles output>); modules(…) }`. The JDK module list is
  the output of Compose's `suggestRuntimeModules` for each edition, written out explicitly.
- `windows { perUserInstall = true; upgradeUuid = …; menu = true; menuGroup = "Photopher";
  dirChooser = false; installationPath = <installFolder> }` (HLD 6.13 "Install folders", ADR 0016
  amended again). The value is one folder name with no path separator: jpackage's per-user MSI
  supports only that without a custom WiX template, and no custom WiX template is used. The
  implementer does not rename the package, post-process the `.msi`, or ship the default (which
  would put the standard edition's install in the app data folder). The package names stay
  `Photopher` and `Photopher with AI`.
- **Verify on the first installer build** (reported by the implementer): both editions install to
  `%LOCALAPPDATA%\Photopher App\` and `%LOCALAPPDATA%\Photopher with AI\`; nothing is installed
  into `%LOCALAPPDATA%\Photopher\`; uninstalling leaves `%LOCALAPPDATA%\Photopher\` as it was.
- No icon in F00 (default). No licence dialog in the installer.
- `javaHome` = the JDK 25 toolchain's installation path.
- `prepareBundledFiles` (`Sync`) into `build/bundled-files/`:
  - `windows/natives/` ← the edition's natives folder;
  - `common/licences/` ← `THIRD-PARTY-NOTICES.txt` (§4.7), the root `LICENSE` as
    `Photopher-LICENSE.txt`, the two LGPL copyright texts from `build/natives-licences/`;
  - `common/models/` (AI only) ← the image encoder from `:prepareModel`.
  Compose merges `common` and `windows` into the app resources folder (`natives\`, `models\`,
  `licences\` beside each other) and passes it as `compose.application.resources.dir`, both to
  `run` and to the installed app.
- `assemble` depends on `createDistributable`.
- `prepareEndToEndResources` (`Sync`) merges `build/bundled-files/common` and
  `build/bundled-files/windows` into `build/e2e-resources/`, giving the same `natives\`, `models\`
  (AI) and `licences\` layout Compose gives the installed app.
- An `endToEndTest` JVM test suite (`src/endToEndTest`), wired into `check`, depending on
  `prepareEndToEndResources`, with system properties `compose.application.resources.dir` =
  `build/e2e-resources` (so `AppDirs.of` resolves `natives` and `models` exactly as when installed,
  and app-ai's `main` path resolves the model the same way), `org.sqlite.lib.path`/`name` pointing
  into `build/e2e-resources/natives`, `onnxruntime.native.path` likewise (AI),
  `skiko.library.path` = a folder holding the Skiko DLL extracted by the task from the pinned
  Skiko runtime jar (`build/e2e-skiko/`), and `java.io.tmpdir` = `build/e2e-tmp` (deleted and
  recreated before the task runs). The tests build `AppDirs` through `AppDirs.of(tempAppData,
  System::getProperty)` and `NativeLibraryPaths.configure(dirs.nativeDir)`, as C-Root does.

`app-ai` adds `app-standard/src/endToEndTest/kotlin` to its own `endToEndTest` Kotlin sources
(`kotlin.sourceSets.named("endToEndTest") { kotlin.srcDir(…) }`), so the shared skeleton tests run
in both editions, against each edition's own bundled files; its AI-only tests sit beside them in
`app-ai/src/endToEndTest` (§13.7).

The `ai` module's `integrationTest` gets `onnxruntime.native.path` = `build/natives/ai` and
`photopher.modelFile` = the verified cached model file (it depends on `:prepareNativesAi` and
`:prepareModel`); it tests `ClipModel` directly and needs no `AppDirs`.

### 4.7 Build checks (C-Licences)

All attach to `check`; they read the prepared files (`build/bundled-files/`, runtime classpaths),
never the `.msi`.

| Task | Where | Fails when |
|---|---|---|
| `checkDependencyLicences` | each edition (depends on gradle-license-report's `generateLicenseReport`) | reads the report's JSON; `DependencyLicenceRule` (§5.9) normalises each dependency's licence names and URLs with `licences/licence-normalizer.json` to SPDX ids and fails when a dependency has no licence, or none of its licences is in `licences/allowed-spdx.txt` |
| `checkBundledParts` | each edition | a curated entry for this edition has a licence not in `licences/allowed-spdx.txt`; a file in `build/bundled-files/**/natives/` or `**/models/` has no curated entry; an image resource (`*.jpg, *.jpeg, *.png, *.webp, *.heic`, any case) on the edition's own project classpath has no curated entry; a curated `sha256` does not match its file |
| `checkNativeFileSet` | each edition | the set of file names in `build/bundled-files/windows/natives/` differs from the curated `natives/…` entries for this edition; the message lists missing and extra names |
| `checkEditionContents` | `app-standard` only | the runtime classpath contains project `:ai` or any artifact of group `com.microsoft.onnxruntime`, or any file named `*.onnx`; or `build/bundled-files` contains a `models` folder, any `*.onnx`, or any file whose name starts with `onnxruntime` |
| `checkSkikoVersion` | each edition | a Skiko module on the runtime classpath is requested or selected at a version other than the catalog's `skiko` (§4.2; `SkikoVersionRule`, §5.9) |
| `checkProjectLicence` | root | `LICENSE` is not the MIT licence text (§6.9) |
| `writeThirdPartyNotice` | each edition (input to `prepareBundledFiles`) | — (writes the notice: the licence report's dependencies with name, version, licence and URL, then every curated entry for the edition) |

gradle-license-report configuration: `configurations = arrayOf("runtimeClasspath")`,
`excludeOwnGroup = true`, renderer JSON only (input to `checkDependencyLicences` and the notice).
The plugin's own `checkLicense` task is not used: the allow-list decision is made once, by
`DependencyLicenceRule`, so it is unit tested and shares `allowed-spdx.txt` with the curated parts.
`licence-normalizer.json` maps licence names and URLs as POMs write them (for example "The Apache
Software License, Version 2.0", `https://opensource.org/licenses/MIT`) to SPDX ids. A dependency
with several licences (dual licensing) passes when any one is allowed.

**The normaliser holds only mappings that a real dependency needs**: each entry is a name or URL
that some dependency in an edition's licence report actually writes, mapped to the one SPDX id it
unambiguously means. No speculative entries "for later", and no entry that guesses between
licences (for example "The BSD License", which does not say which BSD clauses apply, or `CC0-1.0`
treated as public domain): such a dependency fails `checkDependencyLicences` and goes to the owner.
A new dependency that writes another spelling of an already-allowed licence gets its entry in the
same change that adds the dependency. The rule's unit tests (§13.8) use their own small maps; the
real file is only parsed (`the real curated files parse and every curated licence is allowed`).

`licences/allowed-spdx.txt` (one per line, ADR 0003): `MIT`, `Apache-2.0`, `BSD-2-Clause`,
`BSD-3-Clause`, `EPL-1.0`, `EPL-2.0`, `LGPL-2.1-only`, `LGPL-2.1-or-later`, `LGPL-3.0-only`,
`LGPL-3.0-or-later`, `Zlib`, `Libpng`, `IJG`, `FTL`, `Unicode-DFS-2016`, `ICU`, `ISC`, `BSL-1.0`,
`LicenseRef-PublicDomain`, `GPL-2.0-with-classpath-exception`. A dependency whose licence is not
covered fails the build; widening the list or the normaliser's mapping to a new licence is the
owner's decision (ADR 0003), never the implementer's. (There is no `allowed-licences.json`.)

`licences/bundled-parts.json` (array; parsed with Groovy's `JsonSlurper`):

```json
[
  {"path": "natives/sqlitejdbc.dll", "editions": ["standard", "ai"], "name": "SQLite (inside sqlite-jdbc)", "version": "<pinned>", "licence": "LicenseRef-PublicDomain", "source": "org.xerial:sqlite-jdbc jar"},
  {"path": "natives/heif.dll", "editions": ["standard", "ai"], "name": "libheif (decode only)", "version": "<pinned>", "licence": "LGPL-3.0-or-later", "source": "built by vcpkg from native/vcpkg"},
  {"path": "natives/libde265.dll", "editions": ["standard", "ai"], "name": "libde265", "version": "<pinned>", "licence": "LGPL-3.0-only", "source": "built by vcpkg from native/vcpkg"},
  {"path": "natives/onnxruntime.dll", "editions": ["ai"], "name": "ONNX Runtime", "version": "<pinned>", "licence": "MIT", "source": "com.microsoft.onnxruntime:onnxruntime jar"},
  {"path": "natives/onnxruntime4j_jni.dll", "editions": ["ai"], "name": "ONNX Runtime Java binding", "version": "<pinned>", "licence": "MIT", "source": "com.microsoft.onnxruntime:onnxruntime jar"},
  {"path": "natives/onnxruntime_providers_shared.dll", "editions": ["ai"], "name": "ONNX Runtime shared provider loader", "version": "<pinned>", "licence": "MIT", "source": "com.microsoft.onnxruntime:onnxruntime jar"},
  {"path": "models/clip-vit-b32-image-int8.onnx", "editions": ["ai"], "name": "OpenAI CLIP ViT-B/32 image encoder, int8", "version": "openai/CLIP <commit>", "licence": "MIT", "source": "exported and quantised by the Photopher project (tools/clip-export)", "sha256": "<recorded after the export>"},
  {"path": "classpath:photopher/app/skeleton/samples/sample-jpeg.jpg", "editions": ["standard", "ai"], "name": "Sample photo (JPEG)", "licence": "MIT", "source": "made by the Photopher project (media fixture maker)"},
  {"path": "classpath:photopher/app/skeleton/samples/sample-heic.heic", "editions": ["standard", "ai"], "name": "Sample photo (HEIC)", "licence": "MIT", "source": "made by the Photopher project (media fixture maker)"},
  {"path": "runtime", "editions": ["standard", "ai"], "name": "Java runtime (JDK 25)", "version": "<pinned>", "licence": "GPL-2.0-with-classpath-exception", "source": "the JDK 25 toolchain, trimmed by jpackage"}
]
```

The project licence check and the comparison logic are plain Kotlin classes in `build-logic`
(§5.9), unit tested; the tasks only read files and call them.

## 5. Classes and interfaces

Every public type below gets KDoc stating its purpose, contract, and threading or side effects;
the one-line contracts here are the KDoc's substance. **KDoc, comments and build-file comments
carry no traceability ID of any kind** (none of the prefixes in `CLAUDE.md`'s ID register: no
`C-…` component names, `ADR NNNN`, `HQ-nn`, `REQ-…` and so on; the source rule of §13.9 fails on
them). They say the role and the reason in plain words: "the catalog's write side", not
"C-CatalogDb's write side"; "decodes each picture once, the right way up", not "(ADR 0009)". The
headings of this section name components only for the reader of this LLD. References to HLD
section numbers are left out of code too.

```mermaid
classDiagram
    direction LR
    class MetadataReader { <<port>> }
    class ThumbnailMaker { <<port>> }
    class CatalogReader { <<port>> }
    class CatalogWriter { <<port>> }
    class ThumbnailStore { <<port>> }
    class PhotoAnalyzer { <<port>> }
    class AppDataLocation { <<port>> }
    class ImageDecoder { <<port>> }
    ExifMetadataReader ..|> MetadataReader
    PictureDecoder ..|> ImageDecoder
    PreviewMaker ..|> ThumbnailMaker
    CatalogDb ..|> CatalogReader
    CatalogDb ..|> CatalogWriter
    ThumbStore ..|> ThumbnailStore
    ClipImageEmbedder ..|> PhotoAnalyzer
    WindowsAppDataLocation ..|> AppDataLocation
    PortableAppDataLocation ..|> AppDataLocation
    LibheifDecoder ..|> HeicDecoder
    PreviewMaker --> ImageDecoder
    PreviewMaker --> ThumbnailStore
    PictureDecoder --> HeicDecoder
    CatalogDb --> DevelopmentStoreFile
    ThumbStore --> DevelopmentStoreFile
    ClipImageEmbedder --> ClipModel
    SkeletonStateHolder --> SampleIntake
    SkeletonStateHolder --> SampleReadBack
    SampleIntake --> MetadataReader
    SampleIntake --> CatalogWriter
    SampleIntake --> ThumbnailMaker
    SampleReadBack --> CatalogReader
    SampleReadBack --> ThumbnailStore
    AppRoot --> SkeletonStateHolder
    AppRoot --> CatalogDb
    AppRoot --> ThumbStore
    AppRoot --> LibheifLoader
    ThumbStore ..> CatalogIdentity : opened with
    CatalogDb ..> CatalogIdentity : records
```

### 5.1 `core` (C-Domain, partial; ports)

```kotlin
package photopher.core.photo

@JvmInline value class PhotoId(val value: Long)

enum class ImageFormat { JPEG, PNG, HEIC, WEBP }

/** EXIF orientation: how the stored pixels must be turned to be the right way up. */
enum class Orientation(val exifCode: Int) {
    NORMAL(1), MIRROR_HORIZONTAL(2), ROTATE_180(3), MIRROR_VERTICAL(4),
    TRANSPOSE(5), ROTATE_90_CW(6), TRANSVERSE(7), ROTATE_270_CW(8);
    /** True for 5 to 8: the upright picture's width is the stored height. */
    val swapsWidthAndHeight: Boolean get() = exifCode >= 5
    companion object {
        /** Missing or out-of-range codes give [NORMAL]. */
        fun fromExifCode(code: Int?): Orientation
    }
}

data class Camera(val make: String?, val model: String?) {
    companion object { val NOT_RECORDED = Camera(null, null) }
}
data class PixelSize(val width: Int, val height: Int)

/** A photo's own recorded details. Never contains file dates. */
data class PhotoDetails(
    val takenAt: LocalDateTime?,      // as recorded, no time zone; null = no date
    val camera: Camera,
    val orientation: Orientation,
    val pixelSize: PixelSize?,        // stored (not oriented) size; null when the header has none
)

/** A file's size and modified time: shows when a file has changed since it was last read. */
data class Fingerprint(val sizeBytes: Long, val modifiedAtMillis: Long)

enum class Presence { PRESENT, MISSING }
enum class Verdict { PHOTO, LEFT_OUT, NOT_PHOTO }

/** Detects the format from the first bytes; the file name is never consulted. Pure. */
object ImageFormats { fun detect(bytes: ByteArray): ImageFormat? }
```

`ImageFormats.detect` rules: JPEG = `FF D8 FF`; PNG = `89 50 4E 47 0D 0A 1A 0A`; WebP = `RIFF`
at 0 and `WEBP` at 8; HEIC = an `ftyp` box at offset 4 whose major brand or any compatible brand
is one of `heic`, `heix`, `heim`, `heis`, `hevc`, `hevx` (so AVIF, brand `avif`/`mif1` only, is
not HEIC). Anything else, including fewer than 12 bytes, is `null`.

```kotlin
package photopher.core.place

@JvmInline value class DriveIdentity(val value: String)
@JvmInline value class PathKey(val value: String)
/** Drive identity plus the file's path key; stored beside previews. */
@JvmInline value class LocationKey(val value: String)

/** Where an image file is: its drive, its folder's path as given by the OS, its file name. */
data class ImageLocation(val drive: DriveIdentity, val folderPath: String, val fileName: String)

/** The key two paths are compared by: equal keys mean the same place. Pure. */
fun interface PathKeyPolicy { fun keyOf(path: String): PathKey }
/** Windows: each UTF-16 unit through Character.toUpperCase(char); no normalisation. */
object UpperCaseUtf16PathKeys : PathKeyPolicy
/** Case-sensitive platforms: the path unchanged. */
object UnchangedPathKeys : PathKeyPolicy

/** "<drive identity>|<folder path key>/<file name key>". File names never contain '/'. */
fun PathKeyPolicy.locationKeyOf(location: ImageLocation): LocationKey
```

```kotlin
package photopher.core.ports

sealed interface SaveResult<out T> {
    data class Ok<out T>(val value: T) : SaveResult<T>
    /** Nothing was changed. */
    data object DiskFull : SaveResult<Nothing>
}

/** Reads a photo's recorded details. Reads from bytes only; switches to its own context. */
interface MetadataReader {
    /** Version of the reading rules; stored as IMAGE_FILE.details_version. */
    val detailsVersion: Int
    suspend fun read(bytes: ByteArray): MetadataResult
}
sealed interface MetadataResult {
    data class Read(val format: ImageFormat, val details: PhotoDetails) : MetadataResult
    /** Not one of the four formats, empty, or unparseable. */
    data object Damaged : MetadataResult
}

/** What the catalog stores about one image file. autoVerdict is PHOTO or LEFT_OUT (checked in init). */
data class ImageRecord(
    val format: ImageFormat,
    val fingerprint: Fingerprint,
    val details: PhotoDetails,
    val detailsVersion: Int,
    val autoVerdict: Verdict,
)
data class CatalogImage(val id: PhotoId, val location: ImageLocation, val presence: Presence, val record: ImageRecord)

/** The catalog's write side. The single writer: every call runs on the writer context. */
interface CatalogWriter {
    /**
     * Inserts a PRESENT row at [location], creating its drive and folder rows if absent (folder
     * with no parent), or updates the existing row's record in place, keeping its ID and the
     * user's choice. It never judges identity: replacing a different file is a separate
     * operation, added with the scanner.
     */
    suspend fun putImageAt(location: ImageLocation, record: ImageRecord): SaveResult<PhotoId>
}
/** The catalog's read side. Reads run on the IO context, on their own connections. */
interface CatalogReader { suspend fun image(id: PhotoId): CatalogImage? }

/** One stored preview. equals/hashCode compare [jpeg] by content. */
data class StoredPreview(val photoId: PhotoId, val locationKey: LocationKey, val fingerprint: Fingerprint, val jpeg: ByteArray)
/** The preview store: one preview per photo. Writes on the writer context, reads on the IO context. */
interface ThumbnailStore {
    /** Inserts or replaces the photo's preview. */
    suspend fun put(preview: StoredPreview): SaveResult<Unit>
    suspend fun get(id: PhotoId): StoredPreview?
}

/** The bytes of one file, already read by the caller, and what the preview is stored under. equals by content. */
data class PreviewSource(val id: PhotoId, val locationKey: LocationKey, val fingerprint: Fingerprint, val bytes: ByteArray, val orientation: Orientation)
sealed interface ThumbResult { data object Made : ThumbResult; data object Damaged : ThumbResult; data object DiskFull : ThumbResult }
/** Makes a photo's preview from bytes already read and stores it. */
interface ThumbnailMaker { suspend fun make(source: PreviewSource): ThumbResult }

/** Upright pixels: 8-bit RGBA, unpremultiplied, rows packed (4 × width bytes). equals/hashCode by content. Library-free. */
data class RgbaPicture(val width: Int, val height: Int, val rgba: ByteArray)
sealed interface TargetSize {
    /** Scaled so the short side is exactly [edge] (up or down), aspect kept; for previews. A fit-within size is added with the photo view. */
    data class Cover(val edge: Int) : TargetSize
}
sealed interface DecodeResult { data class Decoded(val picture: RgbaPicture) : DecodeResult; data object Damaged : DecodeResult }
/** Decodes bytes already read, the right way up (orientation applied exactly once), scaled. Never throws for bad input; switches to its own context. */
interface ImageDecoder { suspend fun decode(bytes: ByteArray, orientation: Orientation, target: TargetSize): DecodeResult }

/** A catalog file's random identity, made when the file is created; stores keyed by its photo IDs record it. */
@JvmInline value class CatalogIdentity(val value: String)

/** An edition's scan stage. Only the preparation step exists so far; the analysis call is added with the first analyzer run. */
interface PhotoAnalyzer : AutoCloseable {
    /** Loads what the analyzer needs (for CLIP: the model). Switches to its own context. */
    suspend fun prepare(): AnalyzerReadiness
}
sealed interface AnalyzerReadiness { data object Ready : AnalyzerReadiness; data class Unavailable(val reason: String) : AnalyzerReadiness }

/** The OS-specific place of the app data folder (platform port). */
fun interface AppDataLocation { fun root(): AppDataRoot }
sealed interface AppDataRoot { data class Found(val path: Path) : AppDataRoot; data class NotFound(val reason: String) : AppDataRoot }
```

```kotlin
package photopher.core.concurrency
/** The app's coroutine contexts, created once at start-up; tests pass test dispatchers. */
data class AppDispatchers(val io: CoroutineDispatcher, val cpu: CoroutineDispatcher, val writer: CoroutineDispatcher, val ai: CoroutineDispatcher)
```

### 5.2 `platform`

```kotlin
package photopher.platform
enum class OsFamily { WINDOWS, MAC, LINUX; companion object { fun of(osName: String): OsFamily } }  // "Windows…" → WINDOWS, "Mac…" → MAC, else LINUX

/** %LOCALAPPDATA%\Photopher. NotFound when the variable is unset or blank. */
class WindowsAppDataLocation(private val env: (String) -> String?) : AppDataLocation
/** macOS: ~/Library/Application Support/Photopher; Linux: $XDG_DATA_HOME/photopher, else ~/.local/share/photopher. Stub: never run. */
class PortableAppDataLocation(private val os: OsFamily, private val env: (String) -> String?, private val userHome: String) : AppDataLocation
```

### 5.3 `data`

```kotlin
package photopher.data

/** Where Photopher's own files are. Paths only; creates nothing. */
data class AppDirs(val appData: Path, val resources: Path) {
    val catalogFile: Path get() = appData.resolve("catalog.db")
    val previewFile: Path get() = appData.resolve("previews.db")
    val nativeDir: Path get() = resources.resolve("natives")
    val modelDir: Path get() = resources.resolve("models")
    companion object {
        /** Reads compose.application.resources.dir through [property]; null when unset or not a folder. */
        fun of(appData: Path, property: (String) -> String?): AppDirs?
    }
}

/** Why an existing store file was replaced by an empty one on open. */
enum class Replacement { NONE, OTHER_GENERATION, OTHER_CATALOG }

sealed interface StoreOpenResult<out T> {
    /** [replacement] is NONE for a kept file and for a first creation. */
    data class Opened<out T>(val store: T, val replacement: Replacement) : StoreOpenResult<T>
    /** SQLITE_CORRUPT or SQLITE_NOTADB. The file is left as it is. */
    data class Damaged(val cause: Exception) : StoreOpenResult<Nothing>
    data class Failed(val cause: Exception) : StoreOpenResult<Nothing>
}
```

```kotlin
package photopher.data.store
/** Which catalog identity a store file must carry. */
sealed interface IdentityRule {
    /** The catalog itself: keep the recorded identity; a new file records a new random one. */
    data object OwnNewIdentity : IdentityRule
    /** A store keyed by the catalog's photo IDs: it must carry [identity]; a new file records it. */
    data class FilledFor(val identity: CatalogIdentity) : IdentityRule
}
data class OpenedStoreFile(val driver: SqlDriver, val catalogIdentity: CatalogIdentity)

/**
 * Opens one store file, replacing it with an empty one when its development generation differs or
 * (for [IdentityRule.FilledFor]) it was filled for another catalog. Used only by the store
 * owners. Blocking; call off the UI thread. [newIdentity] is injected so tests can fix it.
 */
class DevelopmentStoreFile(
    private val file: Path,
    private val generation: Long,
    private val identityRule: IdentityRule,
    private val schema: SqlSchema<QueryResult.Value<Unit>>,
    private val connectionProperties: Properties,
    private val newIdentity: () -> CatalogIdentity = { CatalogIdentity(UUID.randomUUID().toString()) },
) {
    fun open(): StoreOpenResult<OpenedStoreFile>
}
/** Classifies sqlite-jdbc exceptions by primary result code (code and 0xFF), walking the cause chain. */
internal object SqliteFailures { fun isDiskFull(e: Throwable): Boolean; fun isDamaged(e: Throwable): Boolean }
/** The connection settings every store uses (§7.1), plus [extra] (tests set max_page_count). */
internal fun storeConnectionProperties(extra: Map<String, String> = emptyMap()): Properties
```

```kotlin
package photopher.data.catalog
/** Owns catalog.db. Writes on dispatchers.writer, reads on dispatchers.io. */
class CatalogDb private constructor(…) : CatalogReader, CatalogWriter, AutoCloseable {
    /** This file's catalog identity, recorded when it was created. */
    val identity: CatalogIdentity
    companion object {
        const val GENERATION: Long = 1
        /** Blocking. A new or replaced file gets a new random identity. */
        fun open(file: Path, pathKeys: PathKeyPolicy, dispatchers: AppDispatchers, extraConnectionProperties: Map<String, String> = emptyMap()): StoreOpenResult<CatalogDb>
    }
    override suspend fun putImageAt(location: ImageLocation, record: ImageRecord): SaveResult<PhotoId>
    override suspend fun image(id: PhotoId): CatalogImage?
    override fun close()
}

package photopher.data.previews
/** Owns previews.db. Same context rules. */
class ThumbStore private constructor(…) : ThumbnailStore, AutoCloseable {
    companion object {
        const val GENERATION: Long = 1
        /** Blocking. Opened for [catalogIdentity]: a file filled for another catalog, or of another generation, is replaced by an empty one. */
        fun open(file: Path, catalogIdentity: CatalogIdentity, dispatchers: AppDispatchers, extraConnectionProperties: Map<String, String> = emptyMap()): StoreOpenResult<ThumbStore>
    }
}
```

Change sets (`changes: SharedFlow<ChangeSet>`) are not in F00: nothing follows them yet.

### 5.4 `media`

```kotlin
package photopher.media.metadata
/** Reads recorded details with metadata-extractor, from bytes; runs on [cpu]. detailsVersion = 1. */
class ExifMetadataReader(private val cpu: CoroutineDispatcher) : MetadataReader
internal object RecordedDate { fun parse(text: String?): LocalDateTime? }   // §6.3
internal object CameraText { fun clean(text: String?): String? }           // trims spaces and NULs; blank → null

package photopher.media.decode
/** Decodes pictures. Format from bytes; JPEG/PNG/WebP via Skia, HEIC via [heic]. Runs on [cpu]. Never throws for bad input. */
class PictureDecoder(private val heic: HeicDecoder, private val cpu: CoroutineDispatcher) : ImageDecoder {
    override suspend fun decode(bytes: ByteArray, orientation: Orientation, target: TargetSize): DecodeResult
}
/** Skia ↔ RgbaPicture conversions (copies), used by PictureDecoder and PreviewMaker. */
internal object SkiaPictures {
    fun toImage(picture: RgbaPicture): org.jetbrains.skia.Image      // RGBA_8888, UNPREMUL
    fun toRgba(image: org.jetbrains.skia.Image): RgbaPicture         // readPixels as RGBA_8888, UNPREMUL
}
internal object CompletenessCheck { fun isComplete(bytes: ByteArray, format: ImageFormat): Boolean }   // §6.4
/** Row-major 3×3 affine matrix [scaleX, skewX, transX, skewY, scaleY, transY]; converted to Skia's Matrix33 at use. */
data class AffineTransform(val scaleX: Float, val skewX: Float, val transX: Float, val skewY: Float, val scaleY: Float, val transY: Float) {
    fun map(x: Float, y: Float): Pair<Float, Float>
}
object OrientationMath {
    fun orientedSize(width: Int, height: Int, orientation: Orientation): PixelSize
    /** Maps stored pixel coordinates to upright coordinates (table in §6.4). */
    fun transform(orientation: Orientation, width: Int, height: Int): AffineTransform
}
data class IntSquare(val left: Int, val top: Int, val side: Int)
object CoverScaling {
    /** Size with short side == edge, aspect kept, each side rounded to nearest and at least 1. */
    fun coverSize(width: Int, height: Int, edge: Int): PixelSize
    /** side = min(w, h); left = (w - side) / 2; top = (h - side) / 2 (integer division). */
    fun centreSquare(width: Int, height: Int): IntSquare
}

package photopher.media.heif
sealed interface HeicDecodeResult { data class Decoded(val pixels: RgbaPicture) : HeicDecodeResult; data object Damaged : HeicDecodeResult }
/** The boundary around the native HEIC decoder. Decodes from bytes, never a path. Never throws for bad input. Blocking: call on the CPU context. Container transformations are applied. */
interface HeicDecoder {
    /** [minShortSide]: use the smallest embedded thumbnail whose short side is at least this; null = primary image. */
    fun decode(bytes: ByteArray, minShortSide: Int?): HeicDecodeResult
    /** True when an HEVC decoder is present; false for an encoder. Proves the build is decode-only. */
    fun hasHevcDecoder(): Boolean
    fun hasHevcEncoder(): Boolean
}
internal class LibheifDecoder internal constructor() : HeicDecoder
internal object ThumbnailChoice { fun choose(sizes: List<PixelSize>, minShortSide: Int): Int? }   // index or null
/** Packed RGBA byte count (4 × width × height) for a decoded plane; null when width or height is not positive, stride < 4 × width, or 4L × width × height or stride.toLong() × height exceeds Int.MAX_VALUE. Pure. */
internal object RgbaLayout { fun packedSize(width: Int, height: Int, stride: Int): Int? }

sealed interface HeifLoadResult {
    data class Loaded(val decoder: HeicDecoder) : HeifLoadResult
    data class FileMissing(val file: Path) : HeifLoadResult
    data class LoadFailed(val reason: String) : HeifLoadResult
}
/**
 * Loads libde265 then libheif from [nativeDir] with System.load and calls heif_init. Loading is
 * process-wide (System.load and heif_init act on the whole process), so the "already loaded" flag
 * is a process-wide static (an AtomicBoolean in the companion), not per instance; later calls return
 * a decoder without loading again. [loadLibrary] is injected so tests can simulate a load failure.
 */
class LibheifLoader(private val loadLibrary: (String) -> Unit = System::load) { fun load(nativeDir: Path): HeifLoadResult }
object HeifNativeFiles { const val LIBDE265 = "libde265.dll"; const val LIBHEIF = "heif.dll" }   // Windows names; other platforms add theirs when built

package photopher.media.thumb
/** Preview size and JPEG quality: one fixed value each, used for every preview. The quality is the starting value until the performance baseline fixes it. */
object PreviewSpec { const val EDGE_PX = 240; const val JPEG_QUALITY = 80 }
/** Makes previews: decodes through the ImageDecoder port, crops the centre square, encodes JPEG and stores it. */
class PreviewMaker(private val decoder: ImageDecoder, private val store: ThumbnailStore, private val cpu: CoroutineDispatcher) : ThumbnailMaker
```

`ImageDecoder` is the core port (§5.1); `PictureDecoder` is its only implementation, and
C-ThumbMaker depends only on the port. `RgbaPicture` keeps the port free of Skia; the copies it
costs are small for previews (the decoded picture is already scaled to cover 240 px).

### 5.5 `ai`

```kotlin
package photopher.ai.clip
object ClipModelFiles { const val IMAGE_ENCODER = "clip-vit-b32-image-int8.onnx" }
sealed interface ClipOpenResult {
    data object Opened : ClipOpenResult
    data class FileMissing(val file: Path) : ClipOpenResult
    data class Unusable(val reason: String) : ClipOpenResult
}
/** Holds one ONNX Runtime session on the image encoder. Blocking open; close releases the session. */
class ClipModel(private val imageEncoderFile: Path, private val intraOpThreads: Int = 2) : AutoCloseable {
    fun open(): ClipOpenResult      // idempotent
    override fun close()
}
/** The AI edition's analyzer. prepare() opens the model on [aiContext]. */
class ClipImageEmbedder(private val model: ClipModel, private val aiContext: CoroutineDispatcher) : PhotoAnalyzer
```

### 5.6 `ui` (C-Strings, partial)

Only `ui/src/main/composeResources/values/strings.xml` (§8.2). No Kotlin.

### 5.7 `app-shared` (C-Root, C-Skeleton)

```kotlin
package photopher.app

/** What an edition adds. Analyzers only so far; search arrives with its feature. */
data class EditionFeatures(val analyzers: List<PhotoAnalyzer>)
data class EditionContext(val dirs: AppDirs, val dispatchers: AppDispatchers)

/** The entry both editions' main call. Blocks until the window closes. */
fun launchPhotopher(buildFeatures: (EditionContext) -> EditionFeatures)

/** Sets the library path properties before any of those libraries loads, so each loads from the natives folder. */
object NativeLibraryPaths {
    fun configure(nativeDir: Path, setProperty: (String, String) -> Unit = System::setProperty)
}

/** The production coroutine contexts. */
object ProductionDispatchers {
    fun cpuWorkers(hardwareThreads: Int): Int = max(1, hardwareThreads - 1)
    fun create(hardwareThreads: Int = Runtime.getRuntime().availableProcessors()): AppDispatchers
}

/** Locates app data and bundled files, and makes the app data folder; a failure becomes a start problem shown in the window. */
object AppBootstrap {
    fun locate(location: AppDataLocation, property: (String) -> String?, createDirectories: (Path) -> Unit = { Files.createDirectories(it) }): BootstrapResult
}
sealed interface BootstrapResult { data class Located(val dirs: AppDirs) : BootstrapResult; data class Failed(val problem: StartProblem) : BootstrapResult }

/** The concrete store and decoder openings AppRoot uses; injected so tests can make each one fail. Production: [ProductionOpeners]. */
interface RootOpeners {
    fun openCatalog(file: Path): StoreOpenResult<CatalogDb>
    fun openPreviews(file: Path, catalogIdentity: CatalogIdentity): StoreOpenResult<ThumbStore>
    fun loadHeif(nativeDir: Path): HeifLoadResult
}
class ProductionOpeners(private val pathKeys: PathKeyPolicy, private val dispatchers: AppDispatchers) : RootOpeners

/** Wires the skeleton: the only place that knows the concrete classes. */
class AppRoot(private val dirs: AppDirs, private val dispatchers: AppDispatchers, private val pathKeys: PathKeyPolicy, private val openers: RootOpeners) : AutoCloseable {
    /** Opens catalog.db, then previews.db with the catalog's identity, then loads libheif (blocking). */
    fun open(uiScope: CoroutineScope): RootOpenResult
    override fun close()   // closes whatever it opened
}
sealed interface RootOpenResult { data class Opened(val skeleton: SkeletonStateHolder) : RootOpenResult; data class Failed(val problem: StartProblem) : RootOpenResult }
```

```kotlin
package photopher.app.skeleton

enum class BundledSample(val resourcePath: String, val fileName: String) {
    JPEG("/photopher/app/skeleton/samples/sample-jpeg.jpg", "sample-jpeg.jpg"),
    HEIC("/photopher/app/skeleton/samples/sample-heic.heic", "sample-heic.heic"),
}
/** The placeholder drive and folder the samples' rows hang off. */
object SampleLocation {
    val DRIVE = DriveIdentity("photopher-bundled-samples")
    const val FOLDER_PATH = "bundled-samples"
    fun of(sample: BundledSample) = ImageLocation(DRIVE, FOLDER_PATH, sample.fileName)
}

sealed interface StartProblem {
    data class AppDataNotFound(val reason: String) : StartProblem
    /** The app data folder could not be created (IOException or SecurityException from createDirectories). */
    data class AppDataNotWritable(val detail: String) : StartProblem
    data object BundledFilesNotFound : StartProblem
    data class CatalogUnusable(val detail: String) : StartProblem
    data class PreviewsUnusable(val detail: String) : StartProblem
    data class HeicDecoderUnavailable(val detail: String) : StartProblem
}
sealed interface SampleProblem {
    data object NotBundled : SampleProblem
    data object DetailsUnreadable : SampleProblem
    data object PreviewNotMade : SampleProblem
    data object DiskFull : SampleProblem
    data object NotReadBack : SampleProblem
    data class Unexpected(val detail: String) : SampleProblem
}
sealed interface SampleOutcome {
    val sample: BundledSample
    data class Shown(override val sample: BundledSample, val preview: ImageBitmap, val takenAt: LocalDateTime?, val camera: Camera) : SampleOutcome
    data class NotShown(override val sample: BundledSample, val problem: SampleProblem) : SampleOutcome
}
sealed interface SkeletonState {
    data object Working : SkeletonState
    data class StartFailed(val problem: StartProblem) : SkeletonState
    data class Done(val samples: List<SampleOutcome>) : SkeletonState   // in BundledSample order
}

/** Reads a classpath resource's bytes (Class.getResourceAsStream, never a URL connection) on [io]; null when absent. */
class ClasspathResources(private val io: CoroutineDispatcher, private val anchor: Class<*> = ClasspathResources::class.java) { suspend fun read(path: String): ByteArray? }

sealed interface IntakeResult { data class Stored(val id: PhotoId) : IntakeResult; data class Failed(val problem: SampleProblem) : IntakeResult }
/** Takes one sample into the stores: details to the catalog, preview to the preview store. */
class SampleIntake(
    private val readResource: suspend (String) -> ByteArray?,
    private val metadata: MetadataReader,
    private val writer: CatalogWriter,
    private val thumbs: ThumbnailMaker,
    private val pathKeys: PathKeyPolicy,
) { suspend fun takeIn(sample: BundledSample): IntakeResult }

fun interface PreviewBitmaps { suspend fun decode(jpeg: ByteArray): ImageBitmap? }
/** Skia decode of a stored preview on [cpu]; null if it does not decode. */
class SkiaPreviewBitmaps(private val cpu: CoroutineDispatcher) : PreviewBitmaps
/** Reads one sample back from both stores. */
class SampleReadBack(private val reader: CatalogReader, private val store: ThumbnailStore, private val bitmaps: PreviewBitmaps) {
    suspend fun readBack(sample: BundledSample, id: PhotoId): SampleOutcome
}

/** The skeleton window's state holder (UI thread). */
class SkeletonStateHolder(private val intake: SampleIntake, private val readBack: SampleReadBack, private val uiScope: CoroutineScope) {
    val state: StateFlow<SkeletonState>
    /** Idempotent: a second call does nothing. */
    fun start()
}

/** "Make Model"; the model alone when it already starts with the make (ignoring case); the one recorded; null when neither. */
fun cameraLabel(camera: Camera): String?

@Composable fun SkeletonScreen(state: SkeletonState)
```

### 5.8 `app-standard`, `app-ai`

```kotlin
// photopher/app/standard/Main.kt
fun main() = launchPhotopher { EditionFeatures(analyzers = emptyList()) }

// photopher/app/ai/Main.kt
fun main() = launchPhotopher(::aiEditionFeatures)

/** The AI edition's parts: its analyzer only. Separate from main so the end-to-end test uses the same wiring. */
fun aiEditionFeatures(context: EditionContext) = EditionFeatures(analyzers = listOf(
    ClipImageEmbedder(ClipModel(context.dirs.modelDir.resolve(ClipModelFiles.IMAGE_ENCODER)), context.dispatchers.ai)
))
```
`app-ai`'s `main` only builds and passes its analyzer; C-Root launches its preparation (HLD 4.14).
Neither `main` touches an ONNX Runtime class before `launchPhotopher` has set the library paths:
the paths are set in step 3 of §6.1, and the lambda runs in step 6. Constructing `ClipModel` loads
no ONNX Runtime class (the session is made in `open()`).

### 5.9 `build-logic` check classes (plain Kotlin, unit tested)

```kotlin
data class BundledPart(val path: String, val editions: Set<String>, val name: String, val version: String?, val licence: String, val source: String, val sha256: String?)
object BundledPartsRules {
    /** Entries for [edition] whose licence is not in [allowed]. */
    fun disallowed(parts: List<BundledPart>, edition: String, allowed: Set<String>): List<BundledPart>
    /** Bundled paths (natives/…, models/…, classpath:…) with no entry for [edition]. */
    fun unlisted(parts: List<BundledPart>, edition: String, bundled: Set<String>): Set<String>
    /** Each entry for [edition] with a `sha256` whose bundled file is missing or has another SHA-256, as a readable line; empty = passes. [actualSha256] maps bundled path to its file's SHA-256. */
    fun checksumProblems(parts: List<BundledPart>, edition: String, actualSha256: Map<String, String>): List<String>
}
data class FileSetDifference(val missing: Set<String>, val extra: Set<String>) { val matches: Boolean get() = missing.isEmpty() && extra.isEmpty() }
object NativeFileSet { fun compare(expected: Set<String>, actual: Set<String>): FileSetDifference }   // exact, case-sensitive
object EditionContentsRule {
    /** Each violation as a readable line; empty = passes. */
    fun violations(projectPaths: Set<String>, artifactGroups: Set<String>, classpathFileNames: Set<String>, bundledRelativePaths: Set<String>): List<String>
}
object ProjectLicenceRule { fun isMit(text: String): Boolean }
object CacheKey { fun of(files: List<ByteArray>): String }   // SHA-256 hex, first 16 chars
object InstallFolderName {
    /** Returns [name] when it is one non-blank folder name; otherwise throws GradleException("installFolder must be one folder name with no path separator: '<name>'"). Called by the edition plugin at configuration. */
    fun require(name: String): String   // rejects blank, '\' and '/'
}

/** One request for a Skiko module on a resolved classpath. Serializable: it is a task input. */
data class SkikoRequest(val requestedBy: String, val module: String, val requestedVersion: String, val selectedVersion: String) : java.io.Serializable
object SkikoVersionRule {
    /** One line per request whose requested or selected version differs from [pinned]; empty = passes. An empty [requests] list fails too ("no Skiko module found"), since every edition draws with Skiko. */
    fun violations(requests: List<SkikoRequest>, pinned: String): List<String>
}

/** One runtime dependency as gradle-license-report's JSON lists it. */
data class ReportedDependency(val module: String, val version: String, val licenceNames: List<String>, val licenceUrls: List<String>)
object DependencyLicenceRule {
    /** [normalizer]: licence name or URL → SPDX id. A dependency passes when any of its licences normalises to an id in [allowed]. */
    fun violations(dependencies: List<ReportedDependency>, normalizer: Map<String, String>, allowed: Set<String>): List<String>
}
```

Each check task is a thin wrapper: it reads its files and calls one rule above, failing with the
rule's lines. `checkSkikoVersion` takes `@Input requests: ListProperty<SkikoRequest>` and
`@Input pinnedVersion: Property<String>` from the `editionChecks` extension, so a TestKit fixture
can set them directly without resolving any real dependency.

## 6. Behaviour

### 6.1 Start-up (`launchPhotopher`)

On the thread that called `main` (not the UI thread):

1. `os = OsFamily.of(System.getProperty("os.name"))`; `location` = `WindowsAppDataLocation(System::getenv)`
   on Windows, else `PortableAppDataLocation`.
2. `AppBootstrap.locate(location, System::getProperty)`, in order:
   `AppDataNotFound(reason)` if the root is not found; `BundledFilesNotFound` if `AppDirs.of`
   returns null; then `createDirectories(dirs.appData)`, where an `IOException` or
   `SecurityException` gives `AppDataNotWritable(message)`. Otherwise `Located(dirs)`.
   (The OS is used only in step 1 to choose the `AppDataLocation`.)
3. If located: `NativeLibraryPaths.configure(dirs.nativeDir)` sets, in this order,
   `org.sqlite.lib.path` = nativeDir, `org.sqlite.lib.name` = `sqlitejdbc.dll`,
   `onnxruntime.native.path` = nativeDir, `jna.boot.library.path` = nativeDir,
   `jna.nounpack` = `true` (JNA is not a dependency yet; set now so nothing changes when it comes).
   Nothing before this step loads a native library.
4. `dispatchers = ProductionDispatchers.create()`: `io = Dispatchers.IO.limitedParallelism(8)`,
   `cpu = Dispatchers.Default.limitedParallelism(cpuWorkers(threads))`,
   `writer = Dispatchers.IO.limitedParallelism(1)`, `ai = Dispatchers.Default.limitedParallelism(1)`.
5. `appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)`;
   `uiScope = appScope + Dispatchers.Main` (Swing).
6. If located: `features = buildFeatures(EditionContext(dirs, dispatchers))`;
   `root = AppRoot(dirs, dispatchers, pathKeys, ProductionOpeners(pathKeys, dispatchers))` with
   `pathKeys = UpperCaseUtf16PathKeys` on Windows, `UnchangedPathKeys` otherwise;
   `root.open(uiScope)`. Otherwise `features = EditionFeatures(emptyList())`.
7. `stateFlow` = the holder's `state` when opened, else `MutableStateFlow(StartFailed(problem))`.
8. `holder.start()` (when opened).
9. For each analyzer, C-Root launches its preparation on the AI context (the analyzer switches to
   it): `appScope.launch { val r = analyzer.prepare(); if (r is Unavailable) System.err.println("AI model not loaded: ${r.reason}") }`
   (stderr is temporary, until C-Logging). Never on the UI thread.
10. `application { Window(onCloseRequest = ::exitApplication, title = stringResource(Res.string.app_name),
    state = rememberWindowState(width = 760.dp, height = 520.dp)) { SkeletonScreen(stateFlow.collectAsState().value) } }`.
11. After `application` returns: `runBlocking { withTimeoutOrNull(5.seconds) { appScope.coroutineContext.job.cancelAndJoin() } }`,
    then close every analyzer, then `root.close()` (stores close their drivers). `main` returns.

`AppRoot.open(uiScope)`, blocking, in this order (HLD 3.6, 4.14):
1. `openers.openCatalog(dirs.catalogFile)` → `Damaged`/`Failed` → `Failed(CatalogUnusable(cause.message ?: class name))`.
2. `openers.openPreviews(dirs.previewFile, catalog.identity)` → likewise `PreviewsUnusable`. The
   catalog is always opened first, because the preview store needs its identity.
3. `openers.loadHeif(dirs.nativeDir)` → `FileMissing(f)` → `HeicDecoderUnavailable(f.toString())`;
   `LoadFailed(r)` → `HeicDecoderUnavailable(r)`.
4. Builds `ExifMetadataReader(cpu)`, `PictureDecoder(heic, cpu)`, `PreviewMaker(decoder, thumbStore, cpu)`,
   `SampleIntake(ClasspathResources(io)::read, …)`, `SampleReadBack(catalog, thumbStore, SkiaPreviewBitmaps(cpu))`,
   `SkeletonStateHolder(intake, readBack, uiScope)`.
On a failure at step 2 it closes the catalog; at step 3 it closes the preview store and the
catalog; then it returns `Failed`. `close()` closes whatever is open, once (a second call does
nothing). `ProductionOpeners` calls `CatalogDb.open`, `ThumbStore.open` and `LibheifLoader().load`.

### 6.2 The skeleton (`SkeletonStateHolder.start`)

```
state = Working
uiScope.launch {
  outcomes = coroutineScope { BundledSample.entries.map { s -> async { outcomeFor(s) } }.awaitAll() }
  state = Done(outcomes)
}
outcomeFor(s) =
  try {
    when (val r = intake.takeIn(s)) {
      is Failed -> NotShown(s, r.problem)
      is Stored -> readBack.readBack(s, r.id)
    }
  } catch (e: CancellationException) { throw e }
    catch (e: Exception) { NotShown(s, Unexpected(e.message ?: e::class.simpleName ?: "unknown")) }
```
One sample's failure never stops the other.

`SampleIntake.takeIn(s)`:
1. `bytes = readResource(s.resourcePath) ?: return Failed(NotBundled)`.
2. `metadata.read(bytes)`: `Damaged` → `Failed(DetailsUnreadable)`.
3. `location = SampleLocation.of(s)`; `fingerprint = Fingerprint(bytes.size.toLong(), 0)` (a resource
   has no file time; a constant keeps the row unchanged between starts).
4. `writer.putImageAt(location, ImageRecord(format, fingerprint, details, metadata.detailsVersion, Verdict.PHOTO))`:
   `DiskFull` → `Failed(DiskFull)`.
5. `thumbs.make(PreviewSource(id, pathKeys.locationKeyOf(location), fingerprint, bytes, details.orientation))`:
   `Damaged` → `Failed(PreviewNotMade)`; `DiskFull` → `Failed(DiskFull)`; `Made` → `Stored(id)`.

`SampleReadBack.readBack(s, id)`: `reader.image(id)` and `store.get(id)`; if either is null, or
`bitmaps.decode(preview.jpeg)` is null → `NotShown(s, NotReadBack)`; else
`Shown(s, bitmap, image.record.details.takenAt, image.record.details.camera)`. Everything shown
comes from what was read back, never from the intake's values.

Every start writes the same rows again: the same `PhotoId` each time (upsert keeps the ID), one row
per sample, one preview per photo.

### 6.3 Reading details (`ExifMetadataReader.read`, on `cpu`)

1. Empty bytes, or `ImageFormats.detect(bytes) == null` → `Damaged`.
2. `ImageMetadataReader.readMetadata(ByteArrayInputStream(bytes), bytes.size.toLong())`. Any
   `Exception` (the library throws various runtime exceptions on malformed input, not only
   `ImageProcessingException` and `IOException`) → `Damaged`.
3. **Date taken**: over every `ExifSubIFDDirectory`, the first non-null of
   `RecordedDate.parse(getString(TAG_DATETIME_ORIGINAL))`, then likewise `TAG_DATETIME_DIGITIZED`.
   `RecordedDate.parse`: strip trailing NULs and spaces; must match exactly
   `yyyy:MM:dd HH:mm:ss` (`DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss").withResolverStyle(STRICT)`);
   anything else (blank, all zeros, invalid month or day, extra text) → null.
4. **Camera**: first `ExifIFD0Directory`: `CameraText.clean(getString(TAG_MAKE))`,
   `CameraText.clean(getString(TAG_MODEL))`.
5. **Orientation**: `Orientation.fromExifCode(ifd0.getInteger(TAG_ORIENTATION))`.
6. **Pixel size**: from the format's own directory (`JpegDirectory`, `PngDirectory`, `WebpDirectory`,
   `HeifDirectory`): its image width and height tags; null if either is absent or not positive.
7. → `Read(format, PhotoDetails(...))`. A truncated file whose header parses is `Read`; the decoder
   reports its damage. File dates are never read: the reader has only bytes.

### 6.4 Decoding (`PictureDecoder.decode`, on `cpu`)

1. `format = ImageFormats.detect(bytes) ?: return Damaged`.
2. `if (!CompletenessCheck.isComplete(bytes, format)) return Damaged`:
   - **JPEG**: walk markers from SOI. Before the first SOS, every marker other than SOI, RSTn and
     TEM carries a 2-byte length; skip it (so embedded thumbnails in APP1 are skipped). After an
     SOS header, scan entropy data for the next `FF xx` with `xx` not `00` and not `D0`–`D7`; if it
     is `D9` (EOI) → complete; if it is another marker (for example the next SOS of a progressive
     JPEG, or DHT), process it and continue. Running out of bytes before EOI, or a length running
     past the end → incomplete. Anything after the first EOI is ignored.
   - **PNG**: after the 8-byte signature, walk chunks (length, type, data, CRC); complete when an
     `IEND` chunk lies wholly inside the bytes; incomplete if a chunk runs past the end.
   - **WebP**: complete when `8 + RIFF size (little-endian at offset 4) <= bytes.size`.
   - **HEIC**: always "complete" here; libheif reports truncation.
3. Source picture and the orientation to apply:
   - HEIC: `heic.decode(bytes, minShortSide = target.edge)`; `Damaged` → `Damaged`. RGBA →
     Skia `Image` through `SkiaPictures.toImage`. Orientation
     to apply = `NORMAL`: libheif has already applied the container's rotation and mirroring, and
     the EXIF orientation is **ignored** (ADR 0009, applied once).
   - Others: `Codec.makeFromData(Data.makeFromBytes(bytes))`, then `codec.readPixels()` into a
     Bitmap, then an `Image`. Any exception → `Damaged`. Orientation to apply = `orientation`.
4. `oriented = OrientationMath.orientedSize(w, h, o)`; `out = CoverScaling.coverSize(oriented.width, oriented.height, target.edge)`.
5. Raster N32 premul surface of `out`; clear to opaque white; concat
   `scale(out.width / oriented.width, out.height / oriented.height)` then the orientation transform;
   draw the whole source image with `SamplingMode` `FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)`.
6. → `Decoded(SkiaPictures.toRgba(surface.makeImageSnapshot()))`. Every Skia object is closed
   with `use`; no Skia object leaves `PictureDecoder`.

Orientation transform (stored pixel `(x, y)` in a `W × H` picture → upright position):

| EXIF | Upright size | x' | y' |
|---|---|---|---|
| 1 | W × H | x | y |
| 2 | W × H | W − x | y |
| 3 | W × H | W − x | H − y |
| 4 | W × H | x | H − y |
| 5 | H × W | y | x |
| 6 | H × W | H − y | x |
| 7 | H × W | H − y | W − x |
| 8 | H × W | y | W − x |

### 6.5 HEIC (`LibheifLoader`, `LibheifDecoder`)

`LibheifLoader.load(nativeDir)`: if the process-wide flag is set, return `Loaded(LibheifDecoder())`
at once. Otherwise, for `libde265.dll` then `heif.dll`: missing file → `FileMissing`;
`loadLibrary(absolutePath)` (production: `System.load`), `UnsatisfiedLinkError` →
`LoadFailed(message)`. Then `heif_init(NULL)`; an error code → `LoadFailed("libheif could not start
(code n)")`; a `LinkageError` from the generated bindings (a symbol missing from the loaded
library, for example a libheif of the wrong version) → `LoadFailed(message)`, so a broken native
build becomes a start problem shown in the window instead of an uncaught error. Then set the flag.
Loading libde265 first means Windows finds libheif's dependency already in the process, with no
search path change (HLD 6.12). The generated bindings find symbols through
`SymbolLookup.loaderLookup()`, which sees libraries loaded by the same class loader. The flag is
process-wide (a static `AtomicBoolean`), because `System.load` and `heif_init` are: a second
loader instance must not call `heif_init` again.

`LibheifDecoder.decode(bytes, minShortSide)`, in a confined `Arena`:
1. Copy `bytes` into a native segment that lives until the end (libheif reads it without copying).
2. `ctx = heif_context_alloc()`; `heif_context_set_max_decoding_threads(ctx, 1)`;
   `heif_context_read_from_memory_without_copy(ctx, seg, size, NULL)`.
3. `heif_context_get_primary_image_handle`.
4. If `minShortSide != null`: list thumbnails (`get_number_of_thumbnails`, `get_list_of_thumbnail_IDs`,
   `get_thumbnail` for each, their `get_width`/`get_height`); `ThumbnailChoice.choose` picks the
   smallest (by area) whose `min(width, height) >= minShortSide`; ties → the first. Use it if found.
5. `heif_decode_image(handle, &img, heif_colorspace_RGB, heif_chroma_interleaved_RGBA, NULL)` (NULL
   options: transformations applied). This holds for a thumbnail too: libheif applies the
   thumbnail item's own `irot`/`imir`, so a thumbnail comes out upright like the primary image
   (proved by `heic/rotated-with-thumbnail.heic`, §13.3). Its EXIF orientation is never applied.
6. `w`, `h` from `heif_image_get_primary_width/height`; plane with `heif_channel_interleaved`;
   copy each row (`stride` may exceed `4 * w`) into a packed `ByteArray` of
   `RgbaLayout.packedSize(w, h, stride)` bytes. When that is null (sizes computed in `Long`: `4L *
   w * h` or `stride.toLong() * h` exceeds `Int.MAX_VALUE`, or `stride < 4 * w`) the result is
   `Damaged` (a header can claim any size; the decoder must never throw for it).
7. Any `heif_error.code != heif_error_Ok`, NULL pointer or non-positive size → `Damaged`.
   `finally`: release the image, every handle, free the context.

Native calls run on the caller's thread (the CPU context, HLD 6.1); each decode has its own context.

### 6.6 Making a preview (`PreviewMaker.make`, on `cpu`)

1. `decoder.decode(source.bytes, source.orientation, TargetSize.Cover(PreviewSpec.EDGE_PX))`:
   `Damaged` → `ThumbResult.Damaged` (nothing stored).
2. `sq = CoverScaling.centreSquare(picture.width, picture.height)`; `SkiaPictures.toImage(picture)`;
   draw that square of it into a 240 × 240 surface (same sampling).
3. `jpeg = image.encodeToData(EncodedImageFormat.JPEG, PreviewSpec.JPEG_QUALITY)!!.bytes`
   (null → `Damaged`).
4. `store.put(StoredPreview(source.id, source.locationKey, source.fingerprint, jpeg))`:
   `DiskFull` → `ThumbResult.DiskFull`; `Ok` → `Made`.

### 6.7 Opening a store (`DevelopmentStoreFile.open`)

Every store has a one-row `store_meta(id = 1, generation, catalog_identity)` table (§7.2, §7.3).
For `catalog.db`, `catalog_identity` is its own identity; for `previews.db`, the identity of the
catalog it was filled for.

1. If `file` exists: open `JdbcSqliteDriver("jdbc:sqlite:$file", properties)` and run
   `SELECT generation, catalog_identity FROM store_meta WHERE id = 1` through the driver. Creating
   the driver is inside the same exception handling as the query (a driver that can't be made,
   for example because sqlite-jdbc's DLL doesn't load, gives `Failed`, never an exception out of
   `open()`); "close" below closes the driver only if it was made.
   - another generation, no row, or "no such table" (SQLITE_ERROR) → replace, reason
     `OTHER_GENERATION`;
   - same generation, rule `FilledFor(identity)` and a different `catalog_identity` → replace,
     reason `OTHER_CATALOG`;
   - otherwise → `Opened(OpenedStoreFile(driver, recorded identity), NONE)`;
   - `SqliteFailures.isDamaged(e)` → close, `Damaged(e)` (the file is kept; repair comes later);
   - any other exception → close, `Failed(e)`.

   *Replace* = close the driver, delete `file`, `file-wal`, `file-shm`, `file-journal` if present,
   then step 2 with that reason.
2. Create: the identity to record is `newIdentity()` for `OwnNewIdentity`, or the given identity for
   `FilledFor`. New driver; in one transaction `schema.create(driver)` then
   `INSERT INTO store_meta(id, generation, catalog_identity) VALUES (1, :generation, :identity)` →
   `Opened(OpenedStoreFile(driver, identity), reason or NONE)`. An exception (creating the driver
included) → close the driver if made,
   delete the half-made file (and its `-wal`, `-shm`, `-journal`), `Failed(e)`.

This runs before anything else uses the file and is neither damage nor a message: no flag, nothing
shown (HLD 3.6). A replaced catalog always gets a new identity, so the preview store opened after it
is emptied too; a preview store's own generation change empties only it. The driver is created
without SQLDelight's schema-aware constructor, so SQLDelight's own `user_version` stays untouched
until the first release.

`CatalogDb.open` uses `OwnNewIdentity` and exposes the result's identity as `identity`;
`ThumbStore.open(file, catalogIdentity, …)` uses `FilledFor(catalogIdentity)`.

### 6.8 Catalog writes and reads

`putImageAt`, inside `withContext(writer) { database.transactionWithResult { … } }`:
1. `insertDriveIfAbsent(identity, label = null)`; `driveId = driveIdByIdentity(identity)`.
2. `insertFolderIfAbsent(driveId, folderPath, pathKeys.keyOf(folderPath), parent = null)`;
   `folderId = folderIdAt(driveId, folderKey)`.
3. `upsertImage(...)` with `name_key = pathKeys.keyOf(fileName)`; `imageIdAt(folderId, nameKey)`.
4. → `Ok(PhotoId(id))`. On a `SQLException`, classify **the first `SQLException` thrown inside the
   transaction body**, not the one that leaves `transactionWithResult`: on SQLITE_FULL, SQLite has
   already rolled the transaction back itself, so SQLDelight's own rollback then throws an
   unrelated "no transaction is active" `SQLException` that hides the real cause. The body
   therefore catches `SQLException`, records it in a local `firstFailure` and rethrows; the outer
   `catch (e: SQLException)` classifies `firstFailure ?: e`: `isDiskFull` → `DiskFull` (nothing was
   changed); otherwise that first exception is rethrown (C-Failures classifies it in a later
   feature). `ThumbStore.put` follows the same rule if it ever wraps more than one statement in a
   transaction; with its single `upsertPreview` it classifies the exception it gets.

`image(id)`: `withContext(io)`, `imageById(id)` joined to folder and drive; null when absent.
Mapping: `taken_at` ISO-8601 local date-time text (`DateTimeFormatter.ISO_LOCAL_DATE_TIME`,
seconds precision) ↔ `LocalDateTime`; `orientation` integer ↔ `Orientation.fromExifCode`;
`width`/`height` both non-null ↔ `PixelSize`, else null.

`ThumbStore.put` on `writer` (`upsertPreview`, `isDiskFull` → `DiskFull`); `get` on `io`.

### 6.9 Project licence (`ProjectLicenceRule.isMit`)

Normalise whitespace (every run of whitespace to one space, trim). The text must equal the canonical
MIT text (as in the repository's `LICENSE` today) with its copyright line matched by
`Copyright \(c\) \d{4}(-\d{4})? .+` in place of the literal line. Anything else is false.

## 7. Persistence

### 7.1 Setup

`data/build.gradle.kts`, SQLDelight 2:

```kotlin
sqldelight {
    databases {
        create("CatalogDatabase") {
            packageName.set("photopher.data.catalog.db")
            srcDirs("src/main/sqldelight/catalog")
            dialect(libs.sqldelight.sqlite338.dialect)
        }
        create("PreviewDatabase") {
            packageName.set("photopher.data.previews.db")
            srcDirs("src/main/sqldelight/previews")
            dialect(libs.sqldelight.sqlite338.dialect)
        }
    }
}
```

Connection properties for every store (`storeConnectionProperties`): `journal_mode=WAL`,
`foreign_keys=true`, `synchronous=NORMAL`, `busy_timeout=5000`, plus any `extra`. sqlite-jdbc
applies them to each connection it opens; `JdbcSqliteDriver` keeps one connection per thread, so
the writer and readers use separate connections (WAL).

No `.sqm` migration files exist before the first release (ADR 0020). **Development generations
after F00: catalog 1, previews 1.** Any later LLD that edits a schema raises its store's
`GENERATION` constant.

Enum columns use SQLDelight's `EnumColumnAdapter` (`TEXT AS photopher.core.photo.Presence` etc.,
with `import` lines in the `.sq` file); every other column is mapped by hand as in §6.8.

### 7.2 `catalog/photopher/data/catalog/db/Catalog.sq`

```sql
import photopher.core.photo.ImageFormat;
import photopher.core.photo.Presence;
import photopher.core.photo.Verdict;

CREATE TABLE store_meta (
  id INTEGER PRIMARY KEY NOT NULL CHECK (id = 1),
  generation INTEGER NOT NULL,
  catalog_identity TEXT NOT NULL        -- this catalog's own random identity
);

CREATE TABLE drive (
  id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
  identity TEXT NOT NULL UNIQUE,
  label TEXT
);

CREATE TABLE tracked_folder (
  id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
  drive_id INTEGER NOT NULL REFERENCES drive(id),
  path TEXT NOT NULL,
  path_key TEXT NOT NULL,
  name TEXT,
  name_key TEXT UNIQUE,
  kind TEXT NOT NULL CHECK (kind IN ('USER', 'COPIES')),
  reached_by_outer INTEGER NOT NULL CHECK (reached_by_outer IN (0, 1)),
  added_at INTEGER NOT NULL,
  UNIQUE (drive_id, path_key)
);

CREATE TABLE folder (
  id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
  drive_id INTEGER NOT NULL REFERENCES drive(id),
  path TEXT NOT NULL,
  path_key TEXT NOT NULL,
  parent_id INTEGER REFERENCES folder(id),
  holds_online_only INTEGER NOT NULL DEFAULT 0 CHECK (holds_online_only IN (0, 1)),
  UNIQUE (drive_id, path_key)
);

CREATE TABLE image_file (
  id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
  folder_id INTEGER NOT NULL REFERENCES folder(id),
  name TEXT NOT NULL,
  name_key TEXT NOT NULL,
  presence TEXT AS Presence NOT NULL,
  size_bytes INTEGER NOT NULL,
  modified_at INTEGER NOT NULL,              -- epoch milliseconds
  format TEXT AS ImageFormat NOT NULL,
  auto_verdict TEXT AS Verdict NOT NULL CHECK (auto_verdict IN ('PHOTO', 'LEFT_OUT')),
  user_verdict TEXT AS Verdict CHECK (user_verdict IN ('PHOTO', 'NOT_PHOTO')),
  taken_at TEXT,                             -- ISO-8601 local date-time, as recorded
  camera_make TEXT,
  camera_model TEXT,
  latitude REAL,
  longitude REAL,
  country_code TEXT,
  width INTEGER,
  height INTEGER,
  orientation INTEGER NOT NULL CHECK (orientation BETWEEN 1 AND 8),
  details_version INTEGER NOT NULL,
  UNIQUE (folder_id, name_key)
);

insertDriveIfAbsent:
INSERT INTO drive(identity, label) VALUES (?, ?) ON CONFLICT(identity) DO NOTHING;

driveIdByIdentity:
SELECT id FROM drive WHERE identity = ?;

insertFolderIfAbsent:
INSERT INTO folder(drive_id, path, path_key, parent_id) VALUES (?, ?, ?, ?)
ON CONFLICT(drive_id, path_key) DO NOTHING;

folderIdAt:
SELECT id FROM folder WHERE drive_id = ? AND path_key = ?;

upsertImage:
INSERT INTO image_file(folder_id, name, name_key, presence, size_bytes, modified_at, format,
  auto_verdict, taken_at, camera_make, camera_model, width, height, orientation, details_version)
VALUES (?, ?, ?, 'PRESENT', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
ON CONFLICT(folder_id, name_key) DO UPDATE SET
  name = excluded.name, presence = 'PRESENT', size_bytes = excluded.size_bytes,
  modified_at = excluded.modified_at, format = excluded.format, auto_verdict = excluded.auto_verdict,
  taken_at = excluded.taken_at, camera_make = excluded.camera_make, camera_model = excluded.camera_model,
  width = excluded.width, height = excluded.height, orientation = excluded.orientation,
  details_version = excluded.details_version;

imageIdAt:
SELECT id FROM image_file WHERE folder_id = ? AND name_key = ?;

imageById:
SELECT image_file.*, folder.path AS folder_path, drive.identity AS drive_identity
FROM image_file
JOIN folder ON folder.id = image_file.folder_id
JOIN drive ON drive.id = folder.drive_id
WHERE image_file.id = ?;
```

`latitude`, `longitude`, `country_code` and `user_verdict` are not written in F00 (null). The
columns are the HLD 3.2 set for the four tables F00 and F01 need, so F01 does not have to raise the
generation just to add them. `width`/`height` are nullable (§2, decision 2). No extra indexes yet.

### 7.3 `previews/photopher/data/previews/db/Preview.sq`

```sql
CREATE TABLE store_meta (
  id INTEGER PRIMARY KEY NOT NULL CHECK (id = 1),
  generation INTEGER NOT NULL,
  catalog_identity TEXT NOT NULL        -- the catalog these previews were filled for
);

CREATE TABLE preview (
  photo_id INTEGER PRIMARY KEY NOT NULL,
  location_key TEXT NOT NULL,
  size_bytes INTEGER NOT NULL,
  modified_at INTEGER NOT NULL,
  jpeg BLOB NOT NULL
);

upsertPreview:
INSERT INTO preview(photo_id, location_key, size_bytes, modified_at, jpeg) VALUES (?, ?, ?, ?, ?)
ON CONFLICT(photo_id) DO UPDATE SET location_key = excluded.location_key,
  size_bytes = excluded.size_bytes, modified_at = excluded.modified_at, jpeg = excluded.jpeg;

previewById:
SELECT * FROM preview WHERE photo_id = ?;
```

## 8. UI

### 8.1 The skeleton window (C-Skeleton; temporary, not a UX screen)

F00 cites no UX screen, dialog or message, so there are no UX/V IDs or style-guide tokens here. The
window is built on Compose Foundation only (`BasicText`, `Image`, `Row`, `Column`), with no theme
(the theme arrives with F02). State lives in `SkeletonStateHolder` (`StateFlow<SkeletonState>`);
`SkeletonScreen` is a pure function of that state.

| State | Shows |
|---|---|
| `Working` | Nothing (empty content), as HLD 4.14 says |
| `StartFailed(problem)` | One line: `skeleton_start_failed` with the problem's string as its argument |
| `Done(samples)` | A `Row`, 24 dp between columns, 24 dp padding; one `Column` per sample in `BundledSample` order (below) |

Each sample column (8 dp between lines):
1. Caption: `skeleton_sample_jpeg` or `skeleton_sample_heic`.
2. `Shown`: the preview `Image` at 240 × 240 dp, `contentDescription` = the caption; then
   `skeleton_taken` with the date formatted by
   `DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(Locale.getDefault())`, or
   `skeleton_taken_none`; then `skeleton_camera` with `cameraLabel(camera)`, or `skeleton_camera_none`
   when it is null.
3. `NotShown`: `skeleton_not_shown` with the problem's string.

### 8.2 Strings (`ui/src/main/composeResources/values/strings.xml`)

| Key | Text |
|---|---|
| `app_name` | Photopher |
| `skeleton_sample_jpeg` | JPEG sample |
| `skeleton_sample_heic` | HEIC sample |
| `skeleton_taken` | Date taken: %1$s |
| `skeleton_taken_none` | Date taken: none recorded |
| `skeleton_camera` | Camera: %1$s |
| `skeleton_camera_none` | Camera: none recorded |
| `skeleton_not_shown` | Not shown: %1$s |
| `skeleton_problem_not_bundled` | the sample is missing from the app |
| `skeleton_problem_details` | its details could not be read |
| `skeleton_problem_preview` | its preview could not be made |
| `skeleton_problem_disk_full` | the disk is full |
| `skeleton_problem_not_read_back` | it could not be read back from Photopher's files |
| `skeleton_problem_unexpected` | something unexpected went wrong (%1$s) |
| `skeleton_start_failed` | Photopher could not start: %1$s |
| `skeleton_start_app_data` | its data folder could not be found (%1$s) |
| `skeleton_start_app_data_not_writable` | its data folder could not be made (%1$s) |
| `skeleton_start_bundled_files` | its bundled files could not be found |
| `skeleton_start_catalog` | its catalog could not be opened (%1$s) |
| `skeleton_start_previews` | its preview store could not be opened (%1$s) |
| `skeleton_start_heic` | the HEIC decoder could not be loaded (%1$s) |

The texts above are what the window shows. In `strings.xml` the apostrophe of
`skeleton_problem_not_read_back` ("Photopher's files") is written as the character reference
`&#39;`, so the XML holds no bare `'` and Compose's resource reader shows a plain apostrophe
(`<string name="skeleton_problem_not_read_back">it could not be read back from Photopher&#39;s files</string>`).
Any later string with an apostrophe is written the same way.

Only `app_name` outlives the skeleton. The first feature that shows a UX screen deletes the
`photopher.app.skeleton` package, its sample resources, every `skeleton_` string and the two sample
entries in `licences/bundled-parts.json`, and raises both store generations (HLD 4.14).

## 9. Threading

| Work | Context |
|---|---|
| Bootstrap, `AppRoot.open` (store opening, libheif load) | the `main` thread, before the window (not the UI thread) |
| `SkeletonStateHolder`, `SkeletonScreen` | UI (`Dispatchers.Main`) |
| `ClasspathResources.read`, `CatalogDb.image`, `ThumbStore.get` | `io` |
| `ExifMetadataReader.read`, `PictureDecoder.decode` (and libheif inside it), `PreviewMaker.make`, `SkiaPreviewBitmaps.decode` | `cpu` |
| `CatalogDb.putImageAt`, `ThumbStore.put` | `writer` (one at a time, shared by both stores) |
| `ClipImageEmbedder.prepare` (ONNX session creation; ONNX's own 2 intra-op threads) | `ai` |

Each class switches context itself with `withContext`; callers never need to. The UI thread never
waits on a file, a database or a decode. SQLDelight transactions are non-suspending blocks, so a
transaction stays on one thread and one connection.

**Cancellation.** Closing the window cancels `appScope` (a `SupervisorJob`). A running SQLDelight
transaction finishes or rolls back as a unit; a native libheif or ONNX call is not interruptible and
completes before its coroutine sees the cancellation. C-Root waits up to 5 s for the scope's jobs,
then closes analyzers and stores, so no store is closed under a running write. A failure in one
sample is caught at its boundary (§6.2) and cancels nothing else.

## 10. Error cases

| Failure | Detected by | Shows |
|---|---|---|
| `%LOCALAPPDATA%` unset | `WindowsAppDataLocation` | `StartFailed(AppDataNotFound)` |
| App data folder can't be created (access denied, a file in its place, disk full) | `AppBootstrap.locate` | `StartFailed(AppDataNotWritable)` |
| `compose.application.resources.dir` unset or not a folder | `AppDirs.of` | `StartFailed(BundledFilesNotFound)` |
| sqlite-jdbc DLL missing or wrong (load fails) | store open throws | `StartFailed(CatalogUnusable(…))` |
| `catalog.db` / `previews.db` damaged (CORRUPT, NOTADB) | `DevelopmentStoreFile` | `StartFailed(CatalogUnusable / PreviewsUnusable)`; the file is kept (repair is a later feature) |
| Store file has another generation, or none; or `previews.db` was filled for another catalog | `DevelopmentStoreFile` | nothing: replaced by an empty file |
| libheif or libde265 missing or not loadable, `heif_init` fails, or a bound function is missing (`LinkageError`) | `LibheifLoader` | `StartFailed(HeicDecoderUnavailable)` |
| Sample resource missing | `ClasspathResources` | that sample `NotShown(NotBundled)` |
| Details unreadable | `MetadataResult.Damaged` | `NotShown(DetailsUnreadable)` |
| Picture damaged or unsupported | `DecodeResult.Damaged` | `NotShown(PreviewNotMade)` |
| Disk full on a catalog or preview write | `SaveResult.DiskFull` (SQLITE_FULL) | `NotShown(DiskFull)`; nothing changed by that write (F23 connects it to the real messages) |
| Row or preview not found on read-back, or preview doesn't decode | `SampleReadBack` | `NotShown(NotReadBack)` |
| Any other exception in a sample | the holder's per-sample boundary | `NotShown(Unexpected(message))` |
| CLIP model missing or unusable, or ONNX Runtime's libraries not loadable (`LinkageError`) (AI) | `ClipModel.open` | `AnalyzerReadiness.Unavailable`, written to stderr; nothing in the window (no AI feature is visible) |
| A HEIC header claiming a size too large for one array | `LibheifDecoder` | `Damaged` → `NotShown(PreviewNotMade)` (§6.5 step 6) |
| A crash inside native code | — | the process ends (ADR 0009); nothing more in F00 |
| Model file missing or changed at build time | `prepareModel` | build fails with the message in §4.4 |
| vcpkg, jextract or JDK 25 missing at build time | their tasks / toolchain | build fails naming what is missing |
| Compose asks for a Skiko version other than the catalog's | `checkSkikoVersion` | build fails listing each mismatching request (§4.2) |

`ClipModel.open` details: file missing → `FileMissing`; `OrtException` while creating the session
→ `Unusable(message)`; a `LinkageError` (ONNX Runtime's own libraries can't be loaded from the
natives folder, for example `UnsatisfiedLinkError`) → `Unusable(message)`, so the analyzer reports
`Unavailable` instead of an uncaught error ending its coroutine; after opening, the session must have exactly one input with shape
`[-1, 3, 224, 224]` (float) and one output with shape `[-1, 512]` (float), else `Unusable("unexpected
model shape")` and the session is closed. Session options: `setIntraOpNumThreads(intraOpThreads)`,
`setInterOpNumThreads(1)`, CPU execution provider (the default).

## 11. Fixtures, samples and the fixture maker

### 11.1 Where the images come from

Every image F00 commits is **made by the project** (HLD 7.4) by the fixture maker, from pictures it
draws itself: no person, place or private date. Licence: MIT, the project's own. A `SOURCES.md`
beside each folder of images says so, names the maker task, and lists each file with what it
contains (the tables below). `SOURCES.md` is excluded from the jar (`processResources { exclude("**/SOURCES.md") }`).

### 11.2 The fixture maker

- A source set `fixtureMaker` in `media` (Kotlin), depending on `media`'s `main` output (so it reuses
  `OrientationMath`) and Skiko. Never on any shipped module's runtime classpath (it is not part of
  `main`, and no other module or configuration depends on it), never on a test classpath, never
  shipped (ADR 0021).
- Task `:media:makeFixtures` (`JavaExec`, main `photopher.media.fixtures.MakeFixturesKt`), run by
  hand once; not part of `build` or `check`. It depends on `:buildHeicMakerNatives` and its own
  jextract task `generateHeicMakerBindings` (as §4.4, target package
  `photopher.media.fixtures.heif.bindings`, output `build/generated/jextract-maker`, header from
  the heic-maker cache) adding: `heif_context_get_encoder_for_format`, `heif_encoder_set_lossy_quality`,
  `heif_encoder_release`, `heif_image_create`, `heif_image_add_plane`, `heif_image_get_plane2`
  (the pinned version's non-deprecated form of `heif_image_get_plane`),
  `heif_encoding_options_alloc`, `heif_encoding_options_free`, `heif_context_encode_image`,
  `heif_context_encode_thumbnail`, `heif_context_add_exif_metadata`, `heif_context_write_to_file`,
  structs `heif_encoding_options` plus `heif_color_conversion_options`, `heif_color_profile_nclx`
  and `heif_unci_image_parameters` (needed by the pinned header's declarations of the calls above),
  constants `heif_chroma_interleaved_RGB` and the `heif_orientation`
  values. Its natives (libheif with kvazaar built in, libde265, kvazaar) load from the heic-maker
  cache's `bin`, through `photopher.heicMakerNativeDir`: libde265 and the kvazaar DLL before
  libheif. It asks for the HEVC encoder with `heif_context_get_encoder_for_format(…,
  heif_compression_HEVC, …)`; with this build that is kvazaar.
- **Check after making** (by hand, reported): every HEIC it wrote decodes with the **shipped**
  decode-only libheif (the media integration tests do this). If kvazaar can't be built or its
  files don't decode, the implementer stops and reports (§4.4, x265 fallback; §17 B1).
- Arguments: the two output folders (`media/src/test/resources/fixtures/` and
  `app-shared/src/main/resources/photopher/app/skeleton/samples/`). Deterministic: fixed pictures,
  fixed random seed (`Random(20261215)`) for the random-bytes file.
- **Pictures** are drawn with Skia (shapes only, no text, so no font is involved):
  - *Quadrant pattern*, upright 512 × 256: top-left red `(255,0,0)`, top-right green `(0,255,0)`,
    bottom-left blue `(0,0,255)`, bottom-right yellow `(255,255,0)`. Every colour is different, so
    any wrong rotation or mirroring changes what a quadrant shows.
  - *Scene*, upright 1600 × 1200: sky `(100,160,230)` above y = 720, ground `(70,150,60)` from
    y = 720, a sun disc `(250,220,40)` centred at (400, 300), radius 150. The sun sits top-left, so
    a mirrored or rotated preview is obvious to the eye.
- **Stored pixels for an orientation** are the upright picture drawn through the inverse of
  `OrientationMath.transform(o, …)`, so a correct reader shows the upright picture. Because the
  orientation fixtures are made with the same `OrientationMath` the decoder uses, a wrong table
  would produce fixtures that still "pass"; the independent guard is `OrientationMathTest`'s
  corner table (§13.3), written by hand from the EXIF definition. Keep it independent: never
  derive its expected values from `OrientationMath`.
- **JPEG**: Skia `encodeToData(JPEG, 90)`, then an APP1 `Exif\0\0` segment inserted right after SOI.
  The Exif block is a big-endian TIFF (`MM`) written by the maker: IFD0 with Make (0x010F, ASCII),
  Model (0x0110, ASCII), Orientation (0x0112, SHORT) and the Exif IFD pointer (0x8769); the Exif
  IFD with DateTimeOriginal (0x9003, ASCII, 20 bytes with the NUL). Fields given as null are left
  out; entries sorted by tag.
- **PNG and WebP**: Skia encoders (`PNG`; `WEBP` quality 90). No Exif.
- **HEIC**: `heif_init`; RGB interleaved 8-bit image from the stored pixels; HEVC encoder, lossy
  quality 85; `heif_encoding_options.image_orientation` = the EXIF orientation (libheif then writes
  the container's `irot`/`imir`), `NULL`-equivalent defaults otherwise; Exif block (the same TIFF,
  passed starting at `MM`) through `heif_context_add_exif_metadata`; optional thumbnail through
  `heif_context_encode_thumbnail(…, bbox 320, …)` with the same encoding options (so the thumbnail
  carries the same `image_orientation`); `heif_context_write_to_file`.
  libheif may rewrite the Exif orientation it stores; the tests do not depend on it (§13.3).
- **Truncated files**: the first N bytes of another fixture, as stated per file.

### 11.3 Files

`media/src/test/resources/fixtures/`:

| File | Content | Recorded details |
|---|---|---|
| `formats/pattern-lower.jpg`, `formats/pattern-upper.JPG` | quadrant pattern, orientation 1 | date 2021:06:15 14:30:00, make "Photopher", model "Fixture One" |
| `formats/pattern-lower.png`, `formats/pattern-upper.PNG` | quadrant pattern | none |
| `formats/pattern-lower.webp`, `formats/pattern-upper.WEBP` | quadrant pattern | none |
| `formats/pattern-lower.heic`, `formats/pattern-upper.HEIC` | quadrant pattern, orientation 1, no thumbnail | as the JPEG |
| `formats/png-named-as.jpg` | the PNG's bytes | none |
| `orientation/orientation-1.jpg` … `orientation-8.jpg` | quadrant pattern stored for EXIF orientation n | orientation n; date 2021:06:15 14:30:00; make "Photopher", model "Fixture One" |
| `orientation/heic-container-rotation.heic` | quadrant pattern stored for orientation 6, `image_orientation` 6, Exif orientation 6 given | as the JPEG |
| `heic/with-thumbnail.heic` | scene, orientation 1, 320-box thumbnail (320 × 240) | date 2022:03:01 09:00:00, make "Photopher", model "Fixture Two" |
| `heic/rotated-with-thumbnail.heic` | scene stored for orientation 6, `image_orientation` 6 on the image and its 320-box thumbnail, Exif orientation 6 given | as `with-thumbnail.heic` |
| `problems/truncated.jpg` | first 60% of `formats/pattern-lower.jpg` | — |
| `problems/empty.jpg` | 0 bytes | — |
| `problems/random-bytes.jpg` | 4096 seeded random bytes, first byte forced to `0x00` | — |
| `problems/broken.heic` | first 50% of `formats/pattern-lower.heic` | — |
| `details/no-date.jpg` | quadrant pattern | make "Photopher", model "Fixture One", no date |
| `details/make-without-model.jpg` | quadrant pattern | date 2021:06:15 14:30:00, make "Photopher", no model |

Classifier, identity, GPS and AI fixtures (HLD 7.4) come with the features that use them, made the
same way.

`app-shared/src/main/resources/photopher/app/skeleton/samples/`:

| File | Content | Recorded details |
|---|---|---|
| `sample-jpeg.jpg` | scene stored for orientation 6 (rotated a quarter turn anticlockwise), Exif orientation 6 | date 2024:05:18 10:30:00, make "Photopher", model "Sample JPEG" |
| `sample-heic.heic` | scene stored for orientation 6, `image_orientation` 6, Exif orientation 6 given, no thumbnail | date 2023:08:02 16:45:00, make "Photopher", model "Sample HEIC" |

Both samples are rotated by their own recorded orientation (the JPEG by Exif, the HEIC by its
container), so the window proves both rules.

### 11.4 How the maker is verified

The maker is a one-off tool whose outputs are committed. Instead of unit tests of its own, the media
integration tests (§13.3) check every promise in the tables above: each recorded detail is read back
by C-Metadata, each picture's quadrants or scene colours are checked after decoding, and the
skeleton's end-to-end test checks the samples. A maker bug therefore fails a test.

### 11.5 The HEIC template for F01

Made with the same maker (and kvazaar) by F01 (a new maker mode), never shared with the skeleton's
sample (HLD 4.14 and 7.4: samples go with C-Skeleton; the template is committed in
`tools/perf-dataset`). F01's LLD sets its parameters against HLD 7.4's conditions (about 12 MP,
tiled as phones write it, Exif DateTimeOriginal/Make/Model at paddable lengths, no XMP date,
thumbnail as phones write it). If the pinned libheif cannot encode a tiled grid image, F01 raises
it.

## 12. The CLIP image encoder (one-off export, ADR 0021)

`tools/clip-export/` (not a Gradle module, never shipped; the tooling is ADR 0021's):
- `README.md`: the one-off steps below, and when to repeat them (only when the model changes).
- `requirements.txt`: exact versions of `torch` (CPU), `onnx`, `onnxruntime` (same minor as the Java
  library) and OpenAI's `clip` package from `git+https://github.com/openai/CLIP.git@<pinned commit>`.
- `export_image_encoder.py --out <dir>`:
  1. `model, _ = clip.load("ViT-B/32", device="cpu", jit=False)` (downloads OpenAI's published
     weights once; the package checks their SHA-256);
  2. `visual = model.visual.float().eval()`;
  3. `torch.onnx.export(visual, torch.randn(1, 3, 224, 224), <dir>/clip-vit-b32-image-fp32.onnx,
     input_names=["pixel_values"], output_names=["image_embedding"],
     dynamic_axes={"pixel_values": {0: "batch"}, "image_embedding": {0: "batch"}},
     opset_version=17, do_constant_folding=True)` (the TorchScript exporter, `dynamo=False`);
  4. `onnxruntime.quantization.quantize_dynamic(fp32, <dir>/clip-vit-b32-image-int8.onnx,
     weight_type=QuantType.QInt8, op_types_to_quantize=["MatMul", "Gemm"])`: only the
     transformer's matrix products are quantised; the patch-embedding `Conv` stays fp32 (dynamic
     `ConvInteger` is missing from some CPU kernels and would stop the session from opening);
  5. opens the int8 file with `onnxruntime.InferenceSession(…, providers=["CPUExecutionProvider"])`
     and runs one random batch, checking the output shape is `(1, 512)`;
  6. prints the int8 file's SHA-256.

If the int8 session still won't open (step 5, or `ClipModel.open` returning `Unusable` in the
`ai` integration test), the implementer **stops and returns it to this LLD**; it does not switch to
another quantisation, the fp32 or fp16 file, or other operator lists on its own (ADR 0015 names the
fallback, which is an owner-visible size change).

Steps for the owner or implementer, once, on the development machine: install Python 3.12 or 3.13 (the
pinned `requirements.txt` works on either), create a
virtual environment, `pip install -r requirements.txt`, run the script with
`--out <photopher.buildCache>\models` (by default `%USERPROFILE%\.photopher-build\models`), then record the printed SHA-256 and the CLIP commit
in the model's entry of `licences/bundled-parts.json`. The fp32 file may be deleted. If the cache is
ever lost and the export gives different bytes, the pin is updated deliberately (the bytes are not
guaranteed to be identical between runs).

Licence chain: OpenAI's CLIP code and weights are MIT (ADR 0015); the export and quantisation are
the project's own work. The download is a build-time step on the development machine, like Gradle's
and vcpkg's; the app never downloads anything.

## 13. Tests

Test names are the backtick names below, verbatim. Fixtures are read from the test classpath as
bytes; temp files use `@TempDir`. "Pixel is X" means each channel within ±40 of X, sampled at a
single point.

### 13.1 `core` unit (`src/test`)

`ImageFormatsTest`
- `recognises a JPEG by its first bytes`
- `recognises a PNG by its signature`
- `recognises a WebP by its RIFF and WEBP marks`
- `recognises a HEIC by its ftyp brands`
- `does not take an AVIF for a HEIC`
- `returns no format for random bytes`
- `returns no format for fewer than twelve bytes`

`OrientationTest`
- `maps each EXIF code from one to eight to its orientation`
- `treats a missing or out-of-range code as normal`
- `swaps width and height only for codes five to eight`

`PathKeysTest`
- `upper-cases every UTF-16 unit on Windows` (e.g. `"c:\\Fotos\\äb"` → `"C:\\FOTOS\\ÄB"`)
- `gives non-ASCII case pairs the same key on Windows`
- `does not normalise composed and decomposed forms to the same key`
- `keeps the path unchanged on case-sensitive platforms`
- `builds the location key from drive identity, folder key and file name key`
- `gives the same path on another drive a different location key`

`ImageRecordTest`
- `refuses an automatic verdict of not a photo`

### 13.2 `platform` unit

- `finds the app data folder under LOCALAPPDATA`
- `reports the app data folder as not found when LOCALAPPDATA is unset or blank`
- `uses Application Support on macOS`
- `uses XDG_DATA_HOME on Linux, else the local share folder`
- `recognises Windows, macOS and Linux from the OS name`

### 13.3 `media`

Unit (`src/test`, Skia available):

`RecordedDateTest`
- `parses a recorded date and time`
- `ignores trailing NULs and spaces`
- `reads an all-zero date as no date`
- `reads a blank date as no date`
- `reads an invalid month or day as no date`

`CameraTextTest`
- `trims spaces and NULs`
- `reads a blank value as not recorded`

`CompletenessCheckTest` (byte arrays built in the test)
- `a JPEG that ends before its end marker is incomplete`
- `a JPEG with data after its end marker is complete`
- `a JPEG whose embedded thumbnail ends properly but whose main picture is cut is incomplete`
- `a PNG without IEND is incomplete`
- `a PNG with a chunk running past the end is incomplete`
- `a WebP shorter than its RIFF size is incomplete`

`OrientationMathTest`
- `maps the four corners correctly for each orientation` (parameterised 1 to 8, table §6.4)
- `swaps the upright size for orientations five to eight`

`CoverScalingTest`
- `scales a large picture so its short side is the edge`
- `scales a small picture up so its short side is the edge`
- `takes the centre square of a landscape picture`
- `takes the centre square of a portrait picture`
- `rounds an odd margin down`

`ThumbnailChoiceTest`
- `picks the smallest thumbnail whose short side covers the size`
- `picks none when every thumbnail is too small`
- `picks none when there are no thumbnails`

`RgbaLayoutTest`
- `gives the packed size of a picture whose rows are padded`
- `refuses a picture too large for one array` (e.g. 40000 × 40000)
- `refuses a row stride shorter than the row`
- `refuses a zero or negative size`

`SkiaPicturesTest`
- `converts an RGBA picture to a Skia image and back unchanged`

`PictureDecoderTest` (fake `HeicDecoder`; JPEG bytes made in the test with Skia)
- `ignores the recorded orientation for a HEIC` (fake returns a landscape RGBA picture; decode with
  `ROTATE_90_CW` stays landscape)
- `returns a picture of the cover size as packed RGBA` (`rgba.size == 4 × width × height`)
- `asks the HEIC decoder for thumbnails that cover the target edge`
- `applies the recorded orientation for a JPEG`
- `gives Damaged for bytes of no known format without calling any decoder`
- `gives Damaged when the HEIC decoder does`

`PreviewMakerTest` (fake `ThumbnailStore`; a fake `ImageDecoder` for the first three, the real
`PictureDecoder` with a fake `HeicDecoder` for the last)
- `stores a 240 by 240 JPEG under the photo's id, location key and fingerprint`
- `crops the centre square of the decoded picture` (fake decoder returns a 360 × 240 picture whose
  left and right 60 px are black and middle white; the stored preview's corners are white)
- `stores nothing and reports Damaged when the picture can't be decoded`
- `reports DiskFull when the store is full`
- `makes transparent areas white`

`LibheifLoaderTest` (unit, `@TempDir` as the natives folder, injected `loadLibrary`)
- `reports a missing libde265 or libheif file` (parameterised: either file absent → `FileMissing` naming it; `loadLibrary` never called for the missing one)
- `reports a library that will not load` (`loadLibrary` throws `UnsatisfiedLinkError("bad")` → `LoadFailed("bad")`)
- `loads libde265 before libheif` (records the order of `loadLibrary` calls; stops before `heif_init` by failing the second load)

These run in their own test class with no real load in the same JVM, so the process-wide flag is
never set (the integration source set does the real load).

Integration (`src/integrationTest`, real Skia, real bundled libheif from `photopher.nativeDir`,
fixtures):

`DecodingFixturesTest`
- `decodes every format fixture whatever the case of its extension` (parameterised over the eight
  `formats/pattern-*` files; the decoded quadrants are red, green, blue, yellow)
- `decodes a PNG named as a JPEG`
- `turns each of the eight EXIF orientations the right way up` (parameterised; decoded with the
  orientation C-Metadata reads; upright result is landscape and its quadrants are red, green, blue,
  yellow)
- `applies a HEIC's container rotation exactly once` (decoded with `ROTATE_90_CW` passed explicitly,
  whatever libheif stored in the Exif; result landscape, quadrants correct)
- `uses a HEIC's embedded thumbnail when it covers the preview size` (decoded source is 320 × 240
  before scaling: assert through the fake-free `LibheifDecoder.decode(bytes, 240)` returning 320 ×
  240)
- `decodes a HEIC's primary image when no size is asked for` (1600 × 1200)
- `uses an oriented HEIC's thumbnail and shows it the right way up` (`heic/rotated-with-thumbnail.heic`:
  `LibheifDecoder.decode(bytes, 240)` gives 320 × 240, landscape; then `PictureDecoder` with
  `ROTATE_90_CW` and `PreviewMaker` make a preview whose sun is top-left: at (40,60) sun, at
  (200,40) sky, at (120,220) ground)
- `loading libheif a second time returns a decoder without loading again`
- `gives Damaged for a truncated JPEG without throwing`
- `gives Damaged for an empty file without throwing`
- `gives Damaged for random bytes without throwing`
- `gives Damaged for a broken HEIC without throwing`

`LibheifBuildTest`
- `the bundled libheif has an HEVC decoder and no encoder` (`heif_have_decoder_for_format(HEVC)`
  true; `heif_have_encoder_for_format(HEVC)` false; `heif_get_encoder_descriptors` for HEVC
  returns 0)

`MetadataFixturesTest`
- `reads date taken, make, model and orientation from a JPEG`
- `reads date taken, make and model from a HEIC`
- `reads each orientation fixture's recorded orientation`
- `reads the pixel size of each format`
- `reads no date for a photo with none recorded, whatever its file dates` (copy `details/no-date.jpg`
  to a temp file, set its modified and creation times to 2020-01-01, read the file's bytes)
- `keeps the recorded date when the file dates differ`
- `reads a make without a model`
- `reports Damaged for an empty file and for random bytes`
- `reads the details of a truncated JPEG whose header is whole`

`PreviewFixturesTest` (real `PictureDecoder`, fake store)
- `makes a right-way-up 240 by 240 preview for every orientation fixture` (quadrants at (60,60),
  (180,60), (60,180), (180,180) are red, green, blue, yellow)

### 13.4 `data` integration (real SQLite in `@TempDir`)

`DevelopmentStoreFileTest` (a tiny test schema of one table)
- `creates a new store with the current generation`
- `keeps a store whose generation matches`
- `replaces a store whose generation differs with an empty one`
- `replaces a store with no meta table`
- `records a new identity for a store that owns its identity`
- `records the given identity for a store filled for a catalog`
- `replaces a store filled for another catalog with an empty one` (reason `OTHER_CATALOG`)
- `keeps a store filled for this catalog`
- `reports a file that is not a database as damaged and leaves it in place`
- `deletes a half-made file when creating it fails` (a schema whose `create` throws; afterwards
  neither the file nor its `-wal`/`-shm`/`-journal` exists, and the result is `Failed`)
- `turns on write-ahead logging and foreign keys`

`StoreIdentityTest` (real `CatalogDb` and `ThumbStore`)
- `records a new catalog identity when the catalog is created`
- `keeps the catalog identity when reopened`
- `gives a replaced catalog a new identity` (write a different generation into `store_meta`, reopen)
- `keeps previews filled for this catalog` (put a preview, reopen both, the preview is still there)
- `empties the previews when the catalog was replaced` (replace the catalog as above, reopen previews
  with its new identity: the preview is gone, reason `OTHER_CATALOG`)
- `a previews generation change empties only the previews` (catalog rows and identity unchanged)

`CatalogDbTest`
- `writing the same location twice keeps one row and its id`
- `reads back the details and fingerprint that were written`
- `reads back a photo with no date, camera or pixel size`
- `treats two names that differ only in non-ASCII case as the same location`
- `keeps the user's choice when a row is written again` (set `user_verdict` directly with SQL, then
  `putImageAt` again)
- `returns DiskFull when the database is full and keeps earlier rows` (open with
  `extraConnectionProperties = mapOf("max_page_count" to "<small>")`, write until `DiskFull`, then
  read the first row back)
- `returns nothing for an unknown id`

`ThumbStoreTest`
- `stores and reads back a preview`
- `replaces a photo's preview on a second put`
- `returns DiskFull when the preview store is full`

### 13.5 `ai` integration (real ONNX Runtime from `onnxruntime.native.path`, model from `photopher.modelFile`)

- `opens a session on the bundled image encoder`
- `reports a missing model file`
- `reports a file that is not a model as unusable`
- `the embedder reports ready once the model is open`

### 13.6 `app-shared` unit

`SkeletonStateHolderTest` (fake intake and read-back, test dispatcher)
- `starts in the working state`
- `shows both samples in order once they are read back`
- `shows a sample as not shown with its reason when it fails`
- `shows the other sample when one fails unexpectedly`
- `starts only once when asked twice`

`SampleIntakeTest` (fakes for every port)
- `writes the sample's row at the placeholder location`
- `uses the byte count and a zero modified time as the fingerprint`
- `makes the preview from the same bytes with the recorded orientation`
- `reports a missing resource as not bundled`
- `reports unreadable details and writes nothing`
- `reports a full disk from the catalog and makes no preview`
- `reports a full disk from the preview store`

`SampleReadBackTest`
- `shows what the stores hold, not what was written`
- `reports a missing row or preview as not read back`
- `reports a preview that does not decode as not read back`

`CameraLabelTest`
- `joins make and model`
- `shows only the model when it already starts with the make, ignoring case`
- `shows whichever one is recorded`
- `shows nothing when neither is recorded`

`BootstrapTest`
- `sets the sqlite, ONNX Runtime and JNA library properties to the natives folder`
- `reports bundled files not found when the resources property is unset`
- `reports the app data folder not found`
- `reports an app data folder that can't be created` (injected `createDirectories` throws
  `IOException("denied")` → `AppDataNotWritable("denied")`; also with a regular file in its place,
  using the real `Files.createDirectories`)
- `places the catalog and previews in app data and natives and models under the resources folder`

`ProductionDispatchersTest`
- `uses one fewer CPU worker than hardware threads, at least one`
- `creates IO, CPU, writer and AI contexts with the documented limits` (`create(4)`: launch more
  tasks than each limit on each context, each task records the number running at once behind a
  latch; the peaks are 8, 3, 1 and 1)

`AppRootTest` (fake `RootOpeners`; the catalog and preview fakes are real stores in `@TempDir` or
closeable fakes that record `close()`)
- `opens previews with the catalog's identity`
- `maps a catalog that won't open to a start problem` (`Damaged` and `Failed` → `CatalogUnusable` with the cause's message)
- `maps previews that won't open to a start problem and closes the catalog`
- `maps a missing or unloadable HEIC decoder to a start problem and closes both stores`
- `does not open previews or load libheif when the catalog fails`
- `closes what it opened only once`

`ClasspathResourcesTest` (test resource `photopher/app/skeleton/test-resource.bin`, 3 known bytes)
- `reads a resource's bytes`
- `returns nothing for a missing resource`

### 13.7 End to end (`app-standard`, `app-ai`: `src/endToEndTest`)

Wired as C-Root wires it (`AppRoot` with real stores in a temp app data folder, real natives,
production-like dispatchers; no window). The skeleton tests below live in
`app-standard/src/endToEndTest`; `app-ai` compiles the same folder into its own `endToEndTest` (§4.6,
`srcDir`), so they run in both editions against each edition's bundled files. The AI-only tests
live in `app-ai/src/endToEndTest`. All tests of one edition's suite run in one JVM, so ONNX
Runtime may already be loaded when a skeleton test runs in `app-ai`.
- `takes in both samples and shows them read back from the stores` (state `Done` with two `Shown`;
  dates 2024-05-18T10:30 and 2023-08-02T16:45; models "Sample JPEG" and "Sample HEIC"; both
  `catalog.db` and `previews.db` exist in the temp app data folder)
- `shows each sample's preview the right way up` (decode each stored preview; at (200,40) sky, at
  (120,220) ground, at (40,60) sun, at (200,60) sky)
- `a second start keeps the same rows and ids` (two `image_file` rows, two `preview` rows, same IDs)
- `nothing native is unpacked into the temporary folder` (after the above, `java.io.tmpdir`, which
  the task points at an empty folder, holds no `.dll` anywhere below it). Under Gradle, Skiko is
  pointed at `build/e2e-skiko/` by `skiko.library.path` (§4.6), so it has no reason to unpack;
  the assertion covers only `.dll` files in `java.io.tmpdir`. This test supports criterion 5;
  the owner check (§14 step 3) on the installed app is the proof.
- AI only: `the AI edition prepares the image encoder at start` (calls the `app-ai` main's
  `buildFeatures` lambda, extracted as a top-level `aiEditionFeatures(context)` function the `main`
  passes, with an `EditionContext` built from the test's `AppDirs`; then `prepare()` → `Ready`)
- AI only: `preparing the image encoder leaves nothing in the temporary folder but an empty ONNX
  Runtime folder`. After `prepare()` returns `Ready` (same set-up as the test above; analyzer
  closed afterwards), walk `java.io.tmpdir` (the task's `build/e2e-tmp`), **skipping the test's own
  app data folder and everything in it** (JUnit's `@TempDir` makes it under `java.io.tmpdir`; it
  holds the test's `catalog.db`/`previews.db`, not unpacked code). Then:
  - there is **no regular file** at any depth (so no `.dll` either);
  - every directory directly in `java.io.tmpdir`, other than the app data folder, has a name
    matching `onnxruntime-java\d+` and is **empty**; there is at most one such directory; its absence is
    not a failure (it is the loader's behaviour, not ours, and a later ONNX Runtime may drop it);
  - the failure message lists every unexpected path relative to `java.io.tmpdir`.

  ONNX Runtime 1.32.0's loader always creates that one empty folder with
  `Files.createTempDirectory` in `OnnxRuntime.init()` and removes it only through `deleteOnExit`,
  so it stays while the JVM runs; with every library in `natives\` nothing is written into it. The
  owner has accepted the empty folder as meeting criterion 5 (§14 step 3). If the test finds
  anything else in `java.io.tmpdir` that no first-party code wrote (for example Gradle's own worker
  files), the implementer does **not** widen the exclusion: it reports it back to this LLD.

`AppDirs` comes from `AppDirs.of(tempAppData, System::getProperty)`, so the bundled files are the
merged `build/e2e-resources/` folder the task sets in `compose.application.resources.dir` (§4.6),
the same layout the installer ships; `NativeLibraryPaths.configure(dirs.nativeDir)` runs first.

### 13.8 `build-logic` (JUnit Jupiter under the JUnit BOM; run by the root `check`, §4.3)

Unit:

- `fails a dependency with no licence`
- `fails a licence outside the allowed list`
- `normalises POM names and URLs to SPDX` (e.g. "The Apache Software License, Version 2.0" and
  `https://www.apache.org/licenses/LICENSE-2.0.txt` → `Apache-2.0`)
- `passes a dual licence when one is allowed`
- `a curated part with a licence outside the allowed list fails`
- `a bundled file missing from the curated list fails`
- `a curated checksum that does not match fails`
- `the native file set passes when the names match exactly`
- `the native file set lists missing files`
- `the native file set lists extra files`
- `the edition check fails on the ai project`
- `the edition check fails on an ONNX Runtime artifact`
- `the edition check fails on a model file in the bundled files`
- `the edition check passes for the standard edition's parts`
- `accepts the MIT licence with any copyright line`
- `rejects another licence`
- `rejects an altered MIT text`
- `the cache key changes when a manifest changes`
- `accepts a single install folder name with spaces`
- `rejects an install folder name with a path separator` (parameterised: `Programs\Photopher`,
  `Programs/Photopher`)
- `rejects a blank install folder name`
- `passes when every Skiko request is the pinned version`
- `fails when a library asks for another Skiko version` (the line names the requester and the version)
- `fails when another Skiko version is selected`
- `fails when no Skiko module is on the classpath`
- `the real curated files parse and every curated licence is allowed` (reads the repository's
  `licences/` files through `photopher.repoRoot`)

TestKit (`GradleRunner` on small fixture projects under `build-logic/src/test/resources/projects/`,
each with tiny inputs; each asserts `buildAndFail()` and that the output names the offending item,
and a matching good fixture passes). The fixtures for the edition checks apply **only
`photopher.edition-checks`** and set the `editionChecks` extension's inputs directly (§4.3); the
project licence fixture applies only `photopher.project-licence`:
- `checkDependencyLicences fails the build on a disallowed licence` (a hand-written report JSON
  with one GPL-3.0 dependency; the report task is not run)
- `checkBundledParts fails the build on an unlisted bundled file`
- `checkNativeFileSet fails the build on an extra file`
- `checkEditionContents fails the build on a model file in the standard edition`
- `checkProjectLicence fails the build on a non-MIT licence`
- `checkSkikoVersion fails the build on a second Skiko version` (the fixture sets two
  `SkikoRequest`s, one at another version, and a pinned version)

### 13.9 Source rules (`tools:source-rules`, C-SourceRules)

The test task gets `photopher.repoRoot` and declares the scanned files as inputs.

**Test names in this module.** It is a Java module (`java` + JUnit only), so backtick names are not
available: each test method has a plain camel-case name and carries the name listed below,
verbatim, in `@DisplayName("…")`. The listed names are what reports show and what this LLD means.

**First-party files** (`FirstPartyFiles`, decided from the path relative to the repository root
alone, so it is unit tested): a file whose extension is one of `kt`, `kts`, `java`, `sq`, `xml`,
`py`, `json`, `cmake`, `toml`, `properties`, and that is
- a file directly in the repository root (`settings.gradle.kts`, `build.gradle.kts`,
  `gradle.properties`), or `gradle/libs.versions.toml`; or
- anywhere under `build-logic/`, `tools/`, `native/` or `licences/`; or
- in a module folder (any other top-level folder): its own build file
  (`<module>/build.gradle.kts`) or anything under its `src/`;

and that is **not** inside
- a Gradle output folder: a folder named `build` **with no `src` folder above it** (`build/`,
  `core/build/`, `build-logic/build/`, `tools/source-rules/build/`). A folder named `build` inside
  a `src/` folder is source: `build-logic/src/main/kotlin/photopher/build/` (the package
  `photopher.build`) is first-party and scanned;
- `.gradle/`, `.idea/`, `.git/`, `.kotlin/`, `docs/`, `.claude/`.

`*.md` is never scanned (not a listed extension).

`NoNetworkingTest`
- `first-party code uses no network socket, URL connection or HTTP client type` (Kotlin and Java
  files only; excludes `tools/source-rules/` itself, which must name the types). Fails on any match
  of: `\b(Socket|ServerSocket|DatagramSocket|MulticastSocket|SocketImpl|URLConnection|HttpURLConnection|HttpsURLConnection|JarURLConnection|HttpClient|SocketChannel|ServerSocketChannel|DatagramChannel|AsynchronousSocketChannel|AsynchronousServerSocketChannel)\b`,
  `\bjava\.net\.http\b`, `\.openConnection\s*\(`. Comments count too: write "network" in prose
  instead of naming a type.

`NoTraceabilityIdsTest`
- `first-party code and test names contain no traceability IDs` (all first-party files, including
  this module's). Fails on any match of the ID rule below.

**The ID rule covers every prefix in `CLAUDE.md`'s ID register**, one pattern per row (all
case-sensitive; IDs are written in upper case):

| Register prefix | Pattern |
|---|---|
| `REQ-<AREA>-nn`, `REQ-NFR-<AREA>-nn` | `\bREQ-[A-Z]+(-[A-Z]+)*-\d{2,}\b` |
| `OQ-nn` | `\bOQ-\d{2,}\b` |
| `UX-nn` | `\bUX-\d{2,}\b` |
| `S-nn`, `D-nn`, `M-nn`, `T-nn`, `Q-nn` | `\b[SDMTQ]-\d{2,}\b` |
| `V-Dnn`, `V-Tnn`, `V-Unn` | `\bV-[DTU]\d{2,}\b` |
| `C-…` (HLD component) | `\bC-[A-Z][A-Za-z]+\b` |
| `HQ-nn` | `\bHQ-\d{2,}\b` |
| `CHG-nn` | `\bCHG-\d{2,}\b` |
| `Fnn` | `(?<![\w.#])F\d{2,}\b` (so `Key.F11`, `VK_F11` and `0xFF00` don't match) |
| `ADR NNNN` | `\bADR[ -]?\d{4}\b` (also catches `ADR-0016` and `ADR0016`) |

When the register gains a prefix, the change that adds it adds its pattern here, in `Rules`, and a
matcher case, so the rule and the register never drift apart. HLD section numbers ("HLD 3.6") are
not register IDs and are not matched; §5 keeps them out of code anyway.

Each failure message lists `path:line: matched text`. Tests in the same module (`RuleMatchersTest`):
- `the network rule matches socket, URL connection and HTTP client types`
- `the network rule ignores URI and file paths`
- `the ID rule matches every prefix in the ID register` (at least one example per row of the table
  above, including both `REQ` forms, each of `S`, `D`, `M`, `T`, `Q`, each of `V-D`, `V-T`, `V-U`, a
  component such as `C-Metadata`, `ADR` with a space and with a hyphen, and an `F` ID inside a
  sentence)
- `the ID rule ignores key names, hex numbers and dates` (at least `Key.F11`, `x.F11`, `0xFF00`,
  `0xF1`, `2026-12-15`, `ISO-8601`, `UTF-16`, `SHA-256`, `ABC-Def`, `the C runtime`, `ADR` alone)
- `the file selection takes module sources and build files but not build output or docs` (first
  party: `core/src/main/kotlin/A.kt`, `core/build.gradle.kts`, `build.gradle.kts`,
  `gradle/libs.versions.toml`, `licences/bundled-parts.json`, `tools/clip-export/export.py`,
  `build-logic/src/main/kotlin/photopher/build/CacheKey.kt`; not: `core/build/generated/A.kt`,
  `build-logic/build/classes/A.kt`, `build/tmp/A.kt`, `docs/example.json`, `README.md`,
  `gradle/wrapper/gradle-wrapper.properties`)
- `the scan of the real repository finds its source files` (through `photopher.repoRoot`:
  `licences/bundled-parts.json`, a module source such as `CatalogDb.kt`, a module build file such
  as `core/build.gradle.kts`, and a build-logic class in `photopher/build/` are all in the list; so
  a selection bug that silently scans nothing fails)

This module's own tests build example IDs by concatenation (for example `"REQ" + "-SCAN-01"`), so
the ID rule does not match its own source.

### 13.10 Acceptance criteria to tests and checks

| Criterion | Proved by |
|---|---|
| 1 Both editions from one command; no AI parts in standard | `.\gradlew build` on a clean checkout (manual, reported); `checkEditionContents`; §13.8 edition tests |
| 2 Each edition opens a window titled "Photopher" with both previews right way up, details read back from `%LOCALAPPDATA%\Photopher\` | §13.7 end-to-end tests; manual `.\gradlew :app-standard:run` and `:app-ai:run` (owner sees the window, the title, the two upright scenes and their details; both `.db` files appear in `%LOCALAPPDATA%\Photopher\`) |
| 3 A task builds one `.msi` per edition | `.\gradlew packageInstallers` (manual, reported) |
| 4 Owner: install, start, uninstall on a clean standard account | §14 |
| 5 Owner: nothing unpacked to `%TEMP%` | §14; supported by `nothing native is unpacked into the temporary folder` (both editions) and, for the AI edition, `preparing the image encoder leaves nothing in the temporary folder but an empty ONNX Runtime folder` |
| 6 Decoding, orientations, HEIC rotation, Damaged, no date | §13.3 |
| 7 Licence, native file set and edition checks fail when they should | §13.8 unit and TestKit tests (each check fails the build on bad input); the checks run in `check`; `LibheifBuildTest` (no encoder) |
| 8 Source rules | §13.9 |
| 9 Everything passes | `.\gradlew check` green on the development machine |

## 14. Owner checks (criteria 4 and 5)

On a clean Windows 11 **standard** user account with no other software installed, for each `.msi`
from `app-standard/build/compose/binaries/main/msi/` and `app-ai/…`:
1. Run the installer (accept SmartScreen's "Run anyway": the installers are unsigned, ADR 0016). No
   administrator prompt appears.
2. Start Photopher (or "Photopher with AI") from the Start menu: the window titled "Photopher" shows
   both samples the right way up (sun top-left), with their dates and cameras.
3. With Process Monitor (filter: process name is the app's `.exe`; path begins with `%TEMP%`):
   **no file** is created or written there; any file at all (a `.dll` or anything else, at any
   depth) is a failure; in particular (AI) no `onnxruntime_providers_shared.dll` or other
   `onnxruntime…` file appears. **Expected and acceptable (AI edition only):** one **empty folder**
   named `onnxruntime-java` followed by digits. ONNX Runtime 1.32.0's Java loader always creates
   it at start (`Files.createTempDirectory` in `OnnxRuntime.init()`), writes nothing into it when
   every library is in `natives\`, and deletes it only through `deleteOnExit`, so it stays while
   the app runs and is left behind after a crash or a forced kill. The owner has accepted this
   as meeting criterion 5. A file inside that folder is a failure like any other. The standard
   edition is not expected to create anything in `%TEMP%`; any other folder from either edition is
   reported back to this LLD. With the filter "Operation is Load Image": `sqlitejdbc.dll`,
   `libde265.dll`, `heif.dll`, Skiko's DLL and (AI) `onnxruntime.dll` and `onnxruntime4j_jni.dll`
   load from the install folder. (`onnxruntime_providers_shared.dll` is bundled only so it is never
   unpacked, §4.4; with the CPU provider it is not expected to load, and it is not a failure either
   way.)
4. The install folders are `%LOCALAPPDATA%\Photopher App\` (standard) and
   `%LOCALAPPDATA%\Photopher with AI\` (AI) (HLD 6.13). The installer put nothing in
   `%LOCALAPPDATA%\Photopher\`: only the app's own `catalog.db` and `previews.db` (with their
   `-wal`/`-shm`) appear there once it runs.
5. Close the window; uninstall from Settings › Apps. The install folder is gone;
   `%LOCALAPPDATA%\Photopher\` and its files stay (ADR 0005).

The implementer checks step 4's paths on its own first installer build too (HLD 7.5 check 10) and
reports them.

Do not run both editions at once in F00: single instance (C-Instance) is a later feature.

**Risk to watch in check 3/start:** ONNX Runtime's DLL may need the Microsoft C++ runtime. If the AI
edition fails to load it on the clean account, report it: the fix (bundling the runtime's
`msvcp140.dll`/`vcruntime140*.dll` from the JDK in `natives\`) changes the curated list and comes
back to this LLD.

**ONNX Runtime's empty `%TEMP%` folder (settled, owner decision).** The AI edition's empty
`onnxruntime-java<digits>` folder (step 3) is accepted. No workaround is added (for example
pointing `java.io.tmpdir` elsewhere in the launcher, or deleting the folder ourselves), and the
end-to-end test of §13.7 checks that it stays empty. If a later ONNX Runtime version writes into
it, or creates more than that one folder, that is a criterion 5 failure and comes back to this LLD.

## 15. Clarity versus polish

- **The skeleton window is plain and shows technical reasons** ("its catalog could not be opened
  (…)"), unthemed and in Foundation's defaults. It is seen only by the owner and is removed by the
  first UX screen; clarity for diagnosing the build wins over looks.
- **No app icon** on the installer, the Start menu entry or the window in F00 (no visual item is
  cited). The default icon is less recognisable; it is not shipped to users before the Musts.
- **The installers carry no licence dialog**: the notice is installed beside the app instead, so
  installing stays one simple step.

## 16. Changes to existing code

F00 was first written against an empty repository; the repository's `LICENSE` (MIT) stays as it
is. `.gitignore` and `.gitattributes` are as §4.1 describes (the build cache lives outside the
repository).

The previous revision's changes (single-level install folders, `InstallFolderName`, the
`onnxruntime_providers_shared.dll` entry) are in the code (commit c937a22). The implementer's
deviations the review judged sound are now part of this design and need **no** code change:
`photopher.edition-checks` split from `photopher.edition` (§4.3); `prepareNativesStandard` copying
every vcpkg `bin/*.dll` and `prepareNativeLicences` (§4.4); `kotlin-test-junit5` under the JUnit 6
BOM (§4.2); `org.jetbrains.compose.desktop:desktop` plus `skiko-awt-runtime-windows-x64` (§4.5);
`app-ai` compiling `app-standard`'s end-to-end sources (§4.6, §13.7); `CatalogDb.putImageAt`
keeping the first `SQLException` (§6.8); `LinkageError` handling in `LibheifLoader` and
`ClipModel.open` (§6.5, §10); `&#39;` in `strings.xml` (§8.2); the `.gitignore` and
`.gitattributes` patterns (§4.1).

This revision needs these code changes:

1. **No traceability IDs in code** (§5, §13.9). Remove every register ID from KDoc, comments and
   build-file comments, rewording in plain words: at least `core/.../ports/Ports.kt` (component
   names in the port KDoc), `data/.../AppDirs.kt`, `CatalogDb.kt`, `ThumbStore.kt`,
   `media/build.gradle.kts`, `PictureDecoder.kt`, `HeicDecoder.kt`, `PreviewMaker.kt`,
   `ai/build.gradle.kts`, `app-shared/build.gradle.kts`, `AppRoot.kt`, `SkeletonEndToEndTest.kt`,
   `build-logic/.../DependencyLicenceRule.kt` (`ADR 0003`); the widened rule (item 2) lists every
   remaining one. Drop HLD section numbers from code comments while there.
2. **Source rules** (`tools/source-rules`, §13.9):
   - `Rules.TRACEABILITY_IDS`: the full pattern table (adds `C-…`, `HQ-nn`, `CHG-nn`, `ADR NNNN`;
     `\d{2,}` where the table says so).
   - `FirstPartyFiles.isFirstParty`: a `build` folder is excluded only when no `src` folder is
     above it (today every `build` segment is excluded, so `build-logic/src/main/kotlin/photopher/build/`
     is never scanned); module build files (`<module>/build.gradle.kts`) are first-party (today
     excluded); `.claude/` and `docs/` excluded.
   - `@DisplayName` with the listed name on every test method in the module; rename the ID test to
     `first-party code and test names contain no traceability IDs` and its assertion message to
     match.
   - `RuleMatchersTest`: the example lists of §13.9 (every register row; the extra negatives), the
     corrected file-selection cases (`core/build.gradle.kts` and the `photopher/build/` class are
     now first-party), and the real-repository scan's extra assertions.
3. **AI end-to-end test** (§13.7): add `preparing the image encoder leaves nothing in the
   temporary folder but an empty ONNX Runtime folder` to `app-ai/src/endToEndTest`.
4. **Skiko version check** (§4.2, §4.7, §5.9, §13.8): `SkikoRequest`, `SkikoVersionRule` and their
   unit tests; `CheckSkikoVersionTask`; `EditionChecksExtension` gains `skikoRequests:
   ListProperty<SkikoRequest>` and `pinnedSkikoVersion: Property<String>`;
   `photopher.edition-checks` registers `checkSkikoVersion` on `check`; `photopher.edition` fills
   both from the runtime classpath's resolution result and `libs.findVersion("skiko")`; a TestKit
   fixture pair under `build-logic/src/test/resources/projects/skiko-version/`.
5. **Licence normaliser** (§4.7): remove `"CC0-1.0"` and `"The BSD License"` from
   `licences/licence-normalizer.json`. Then check the remaining entries against both editions'
   licence reports (`build/licence-report/licence-report.json`) and remove every entry no current
   dependency writes; list the removed entries in the report. If a removal makes
   `checkDependencyLicences` fail, the entry was needed: put it back and say which dependency uses
   it.
6. **`LibheifDecoder`** (§5.4, §6.5): add `RgbaLayout.packedSize` and its tests; the decoder returns
   `Damaged` when it is null instead of overflowing `Int` or throwing.
7. **`DevelopmentStoreFile`** (§6.7): create the driver inside the exception handling in both the
   open and the create path, so a driver that can't be made gives `Failed`.
8. **KDoc**: add KDoc to every public type that still lacks it (CLAUDE.md coding rule 2), worded
   without IDs.
9. **build-logic tests** (§13.8): add the four Skiko rule tests and the Skiko TestKit test; the
   other listed tests are unchanged.

## 17. Open questions

**Blocking implementation start:** none. Both earlier blocking questions are now covered by ADR 0021
(accepted by the owner).

**Conditional (blocking only if they happen; the implementer stops and returns them):**

- **B1. HEVC encoder for the HEIC files: kvazaar first, x265 only with approval.** The maker uses
  kvazaar (BSD-3-Clause, ADR 0021; no approval needed), built into a dev-only libheif with its own
  triplet and cache (§4.4, §11.2), never shipped. If kvazaar can't be built with the pinned vcpkg
  baseline, or the files it makes don't decode with the shipped libheif, the fallback is x265
  (GPL-2.0), which needs the owner's explicit approval under ADR 0021 and ADR 0003. The
  implementer then stops and asks; it does not switch on its own.
- **B2. The one-off CLIP export** (§12) uses the Python tooling ADR 0021 covers, run once by the
  owner or the implementer on the development machine; the AI edition's build needs the pinned
  model file it produces. It blocks the AI edition's build only until that run is done. If the
  int8 session won't open even with `MatMul`/`Gemm`-only quantisation, the implementer stops and
  returns it to this LLD (§12).
- **B3. Install folder (settled).** The pinned Compose DSL sets jpackage's install directory
  through `windows { installationPath }`, which takes one folder name; HLD 6.13 and ADR 0016
  (amended again) now use single-level names, `Photopher App` and `Photopher with AI` (§4.6). Still
  conditional: if the first installer build puts either edition anywhere other than
  `%LOCALAPPDATA%\Photopher App\` / `%LOCALAPPDATA%\Photopher with AI\`, the implementer stops and
  returns it to the architect. No workaround on its own.

**Settled in this revision:** ONNX Runtime's empty `onnxruntime-java<digits>` folder in `%TEMP%`
is accepted by the owner as meeting criterion 5 (§14 step 3); it replaces the earlier conditional
risk.

**Deferred:** none new. (F01 decides the HEIC template's parameters, §11.5.)

**ID register:** no new kind of ID.

## 18. Notes for the following features

- F01 extends `PhotoAnalyzer` with the analysis call (its analyzer reaches pixels through the core
  `ImageDecoder` port), adds C-Files and the scanner's writer operations, fixes
  `PreviewSpec.JPEG_QUALITY`, and makes the HEIC template with the maker (kvazaar).
- F04 adds a fit-within `TargetSize` for the photo view.
- The first feature with a UX screen removes C-Skeleton (§8.2) and raises both generations.
- C-Logging replaces the one `System.err` line (§6.1 step 9).
