import com.github.jk1.license.render.JsonReportRenderer
import org.gradle.api.artifacts.component.ModuleComponentSelector
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import photopher.build.EditionChecksExtension
import photopher.build.EditionJvmArgs
import photopher.build.InstallFolderName
import photopher.build.PerfRunLock
import photopher.build.PhotopherEditionExtension
import photopher.build.SkikoRequest
import photopher.build.TwoCoreRunTask

/*
 * One edition of the app: the Compose desktop application and its Windows installer, the files
 * bundled beside it (natives, models, licences), the licence report and checks, and the
 * end-to-end test suite that runs against the same layout the installed app has.
 */
plugins {
    id("photopher.kotlin-jvm")
    id("photopher.edition-checks")
    id("photopher.compose")
    id("com.github.jk1.dependency-license-report")
}

val libs = the<VersionCatalogsExtension>().named("libs")
val edition = extensions.create<PhotopherEditionExtension>("photopherEdition")
val checks = the<EditionChecksExtension>()

val bundledFiles = layout.buildDirectory.dir("bundled-files")
val e2eResources = layout.buildDirectory.dir("e2e-resources")
val e2eSkiko = layout.buildDirectory.dir("e2e-skiko")
val e2eTmp = layout.buildDirectory.dir("e2e-tmp")
val rootTasks = rootProject.tasks

// ---- Licence report (JSON only: the allow-list decision is made by checkDependencyLicences) ----

licenseReport {
    configurations = arrayOf("runtimeClasspath")
    excludeOwnGroup = true
    outputDir = layout.buildDirectory.dir("licence-report").get().asFile.path
    renderers = arrayOf(JsonReportRenderer("licence-report.json", false))
}

// ---- The checks look at the real build ----

checks.edition.set(edition.edition)
checks.licenceReportFile.set(layout.buildDirectory.file("licence-report/licence-report.json"))
checks.bundledFilesDir.set(bundledFiles)

val runtimeClasspath = configurations.named("runtimeClasspath")
checks.runtimeClasspath.from(runtimeClasspath)
// The first-party code on the classpath: this project's own output and the jars of project dependencies.
checks.ownClasspath.from(sourceSets.main.map { it.output })
checks.ownClasspath.from(
    runtimeClasspath.map { configuration ->
        configuration.incoming.artifactView { componentFilter { it is ProjectComponentIdentifier } }.files
    },
)
checks.classpathProjectPaths.set(
    runtimeClasspath.map { configuration ->
        configuration.incoming.resolutionResult.allComponents
            .mapNotNull { (it.id as? ProjectComponentIdentifier)?.projectPath }.toSet()
    },
)
checks.classpathArtifactGroups.set(
    runtimeClasspath.map { configuration ->
        configuration.incoming.resolutionResult.allComponents.mapNotNull { it.moduleVersion?.group }.toSet()
    },
)

checks.pinnedSkikoVersion.set(libs.findVersion("skiko").get().requiredVersion)
checks.skikoRequests.set(
    runtimeClasspath.map { configuration ->
        configuration.incoming.resolutionResult.allDependencies
            .filterIsInstance<ResolvedDependencyResult>()
            .mapNotNull { dependency ->
                val requested = dependency.requested as? ModuleComponentSelector ?: return@mapNotNull null
                if (requested.group != "org.jetbrains.skiko") return@mapNotNull null
                SkikoRequest(
                    requestedBy = dependency.from.id.displayName,
                    module = "${requested.group}:${requested.module}",
                    requestedVersion = requested.version,
                    selectedVersion = dependency.selected.moduleVersion?.version ?: "unknown",
                )
            }
    },
)

tasks.named("checkDependencyLicences") { dependsOn("generateLicenseReport") }
tasks.named("writeThirdPartyNotice") { dependsOn("generateLicenseReport") }

// ---- Bundled files: what sits beside the app, in the shape the installed app has ----

val prepareBundledFiles = tasks.register<Sync>("prepareBundledFiles") {
    description = "Collects the natives, models and licence texts that ship beside the app."
    into(bundledFiles)
    val nativesTask = edition.edition.map { if (it == "ai") "prepareNativesAi" else "prepareNativesStandard" }
    from(nativesTask.flatMap { rootTasks.named(it) }) { into("windows/natives") }
    from(tasks.named("writeThirdPartyNotice")) { into("common/licences") }
    from(rootProject.layout.projectDirectory.file("LICENSE")) {
        into("common/licences")
        rename { "Photopher-LICENSE.txt" }
    }
    // The LGPL libraries' licence texts are part of what the installer ships.
    from(rootTasks.named("prepareNativeLicences")) { into("common/licences") }
}

// The AI edition's model comes from the root project's `prepareModel` task (it verifies the pinned file).
afterEvaluate {
    if (edition.edition.get() == "ai") {
        // The model's own task verifies the pinned file, so the bundled copy is always the checked one.
        prepareBundledFiles.configure { from(rootTasks.named("prepareModel")) { into("common/models") } }
    }
}

// ---- The Compose application and its installer ----

compose.desktop {
    application {
        // Compose decides which installer tasks exist as soon as the project is evaluated, so the format is set now.
        nativeDistributions { targetFormats(TargetFormat.Msi) }
        // The rest comes from the edition's own block, which is set after this plugin is applied.
        afterEvaluate {
            mainClass = edition.mainClass.get()
            javaHome = the<JavaToolchainService>()
                .launcherFor(the<JavaPluginExtension>().toolchain).get().metadata.installationPath.asFile.absolutePath
            jvmArgs += EditionJvmArgs.of(edition.maxHeap.get())
            nativeDistributions {
                packageName = edition.packageName.get()
                packageVersion = "0.1.0"
                appResourcesRootDir.set(bundledFiles)
                modules(*edition.runtimeModules.get().toTypedArray())
                windows {
                    perUserInstall = true
                    upgradeUuid = edition.upgradeUuid.get()
                    menu = true
                    menuGroup = "Photopher"
                    dirChooser = false
                    installationPath = InstallFolderName.require(edition.installFolder.get())
                }
            }
        }
    }
}

// Everything that reads the app's resources folder needs it prepared first.
tasks.matching { it.name == "prepareAppResources" || it.name == "run" }.configureEach { dependsOn(prepareBundledFiles) }
tasks.named("assemble") { dependsOn("createDistributable") }

// ---- End-to-end tests: the shipped layout, real stores in a temporary app data folder, no window ----

val prepareEndToEndResources = tasks.register<Sync>("prepareEndToEndResources") {
    description = "Merges the bundled files' common and windows folders, as Compose does for the installed app."
    into(e2eResources)
    from(prepareBundledFiles.map { bundledFiles.get().dir("common") })
    from(prepareBundledFiles.map { bundledFiles.get().dir("windows") })
}

val skikoRuntimeJar = configurations.detachedConfiguration(
    dependencies.create(libs.findLibrary("skiko-awt-runtime-windows-x64").get().get()),
).apply { isTransitive = false }

// Skiko loads its DLL from here instead of unpacking it into the temporary folder.
val prepareEndToEndSkiko = tasks.register<Sync>("prepareEndToEndSkiko") {
    description = "Extracts Skiko's native files for the end-to-end tests."
    into(e2eSkiko)
    from(provider { zipTree(skikoRuntimeJar.singleFile) }) {
        exclude("META-INF/**", "**/*.class")
        eachFile { path = name }
        includeEmptyDirs = false
    }
}

testing {
    suites {
        register<JvmTestSuite>("endToEndTest") {
            dependencies {
                implementation(project())
                implementation(project(":core"))
                implementation(project(":data"))
                implementation(project(":media"))
                implementation(project(":app-shared"))
                // The window's parts (UiParts) are what the wired app hands to the screens; the tests drive them.
                implementation(project(":ui"))
                implementation(libs.findLibrary("skiko-awt").get())
                implementation(libs.findLibrary("compose-desktop").get())
            }
            targets.all {
                testTask.configure {
                    shouldRunAfter(tasks.named("test"), tasks.named("integrationTest"))
                    dependsOn(prepareEndToEndResources, prepareEndToEndSkiko)
                    val resources = e2eResources.get().asFile
                    systemProperty("compose.application.resources.dir", resources.absolutePath)
                    systemProperty("org.sqlite.lib.path", resources.resolve("natives").absolutePath)
                    systemProperty("onnxruntime.native.path", resources.resolve("natives").absolutePath)
                    systemProperty("jna.boot.library.path", resources.resolve("natives").absolutePath)
                    systemProperty("skiko.library.path", e2eSkiko.get().asFile.absolutePath)
                    val tmp = e2eTmp.get().asFile
                    systemProperty("java.io.tmpdir", tmp.absolutePath)
                    // The "nothing is unpacked into the temporary folder" test needs it empty to start with.
                    doFirst {
                        tmp.deleteRecursively()
                        tmp.mkdirs()
                    }
                }
            }
        }
    }
}
// The first-run tests fill their temp folders from the media module's committed fixture pictures, read from there so each stays committed once.
sourceSets.named("endToEndTest") { resources.srcDir(rootProject.file("media/src/test/resources")) }
configurations.named("endToEndTestImplementation") { extendsFrom(configurations.getByName("testImplementation")) }
configurations.named("endToEndTestRuntimeOnly") { extendsFrom(configurations.getByName("testRuntimeOnly")) }
tasks.named("check") { dependsOn(testing.suites.named("endToEndTest")) }

// The Compose compiler plugin (required by the Compose plugin) wants the runtime on every compile classpath.
dependencies { "implementation"(libs.findLibrary("compose-runtime").get()) }

// The checks read the prepared bundled files.
tasks.matching { it.name in setOf("checkBundledParts", "checkNativeFileSet", "checkEditionContents") }
    .configureEach { dependsOn(prepareBundledFiles) }

// ---- Timing harness: the `perfReport` source set, kept apart from the shipped app ----

// Its own source set, so the harness, the generator and the HEIC template never reach `runtimeClasspath`, which
// the licence report, the edition contents check and the bundled-parts check read.
val perfReportSources = sourceSets.create("perfReport")
configurations.named("perfReportImplementation") { extendsFrom(configurations.getByName("implementation")) }
configurations.named("perfReportRuntimeOnly") { extendsFrom(configurations.getByName("runtimeOnly")) }
dependencies {
    "perfReportImplementation"(sourceSets.main.map { it.output })
    "perfReportImplementation"(project(":tools:perf-report"))
}

val twoCoresLauncher = configurations.create("twoCoresLauncher") {
    isCanBeConsumed = false
    isCanBeResolved = true
}
dependencies { twoCoresLauncher(project(":tools:two-cores")) }

// Two timing runs never overlap, even with --parallel.
val perfRunLock = gradle.sharedServices.registerIfAbsent("perfRunLock", PerfRunLock::class) { maxParallelUsages.set(1) }

afterEvaluate {
    val editionName = edition.edition.get()
    val heapArgs = EditionJvmArgs.of(edition.maxHeap.get())
    val toolchain = the<JavaToolchainService>().launcherFor(the<JavaPluginExtension>().toolchain)
    val repoRoot = rootProject.layout.projectDirectory.asFile.absolutePath
    val target = providers.gradleProperty("perfTarget")
    val count = providers.gradleProperty("perfCount").orElse("10000")
    val seed = providers.gradleProperty("perfSeed").orElse("1")
    val libraryTask = ":tools:perf-dataset:generatePerfLibrary"
    val resourceTasks = listOf(prepareEndToEndResources, prepareEndToEndSkiko)

    // The folders and properties the shipped app is run with: the prepared resources and Skiko's DLL folder.
    val runProperties = providers.provider {
        mapOf(
            "compose.application.resources.dir" to e2eResources.get().asFile.absolutePath,
            "skiko.library.path" to e2eSkiko.get().asFile.absolutePath,
            "photopher.repoRoot" to repoRoot,
        )
    }
    val reportArgs = providers.provider {
        listOf("--target", target.get(), "--count", count.get(), "--seed", seed.get())
    }

    tasks.register<TwoCoreRunTask>("perfReport") {
        description = "Runs the timing report for this edition, limited to two cores. -PperfTarget=<folder> is required."
        group = "performance"
        dependsOn(libraryTask, resourceTasks)
        usesService(perfRunLock)
        launcherClasspath.from(twoCoresLauncher)
        programClasspath.from(perfReportSources.runtimeClasspath)
        mainClass.set("photopher.app.$editionName.perf.PerfReportMainKt")
        jvmArgs.set(heapArgs)
        systemProperties.set(runProperties)
        programArgs.set(reportArgs)
        javaLauncher.set(toolchain)
        argFileDir.set(layout.buildDirectory.dir("two-cores"))
    }

    tasks.register<TwoCoreRunTask>("runTwoCores") {
        description = "Runs this edition's app limited to two cores, from outside it."
        group = "performance"
        dependsOn(prepareBundledFiles, resourceTasks)
        usesService(perfRunLock)
        launcherClasspath.from(twoCoresLauncher)
        programClasspath.from(sourceSets.main.map { it.runtimeClasspath })
        mainClass.set(edition.mainClass)
        jvmArgs.set(heapArgs)
        systemProperties.set(runProperties)
        javaLauncher.set(toolchain)
        argFileDir.set(layout.buildDirectory.dir("two-cores"))
    }

    // The decoder and preview maker are the same in both editions, so the pre-checks run in the standard one only.
    if (editionName == "standard") {
        tasks.register<JavaExec>("perfPreChecks") {
            description = "For the implementer: not limited. Measures the preview quality and the JPEG decoding route only."
            group = "performance"
            dependsOn(libraryTask, resourceTasks)
            usesService(perfRunLock)
            classpath = perfReportSources.runtimeClasspath
            mainClass.set("photopher.app.$editionName.perf.PerfReportMainKt")
            javaLauncher.set(toolchain)
            jvmArgs(heapArgs)
            doFirst { runProperties.get().forEach { (key, value) -> systemProperty(key, value) } }
            argumentProviders += CommandLineArgumentProvider { reportArgs.get() + "--pre-checks" }
        }
    }
}
