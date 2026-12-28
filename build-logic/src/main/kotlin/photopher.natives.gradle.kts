import photopher.build.CacheKey
import photopher.build.VcpkgInstallTask

/*
 * Native libraries the app loads from its own folder (root project).
 *
 * - The SQLite library is taken out of the pinned sqlite-jdbc jar, and JNA's (which the folder picker uses) out
 *   of the pinned JNA jar.
 * - libheif and libde265 (decode only) are built by vcpkg from native/vcpkg into a cache folder
 *   outside build/, so `clean` keeps them.
 * - The AI edition adds ONNX Runtime's files, taken out of the pinned onnxruntime jar.
 * - A second, development-only vcpkg build (native/heic-maker) gives the fixture maker a libheif
 *   with an HEVC encoder. Nothing shipped or tested reads it.
 */
plugins {
    id("lifecycle-base")
}

val libs = the<VersionCatalogsExtension>().named("libs")

/** The local cache root for natives and the model (never under build/). */
val buildCache: Provider<Directory> = providers.gradleProperty("photopher.buildCache")
    .orElse(providers.systemProperty("user.home").map { "$it/.photopher-build" })
    .flatMap { path -> layout.dir(provider { file(path) }) }

/** A cache folder name that changes whenever the manifest, its configuration or the triplet does. */
fun cacheKey(vararg files: File): String = CacheKey.of(files.map { it.readBytes() })

// Detached configurations, so the extracted DLLs always match the jars the modules use.
fun jarOf(library: String): Configuration =
    configurations.detachedConfiguration(dependencies.create(libs.findLibrary(library).get().get()))
        .apply { isTransitive = false }

val sqliteJdbcJar = jarOf("sqlite-jdbc")
val jnaJar = jarOf("jna")
val onnxRuntimeJar = jarOf("onnxruntime")

/** Registers a vcpkg build of [folder] ("native/vcpkg" or "native/heic-maker") into `<cache>/<kind>/<key>/installed`. */
fun registerVcpkgBuild(name: String, folder: String, triplet: String, kind: String, taskDescription: String) =
    tasks.register<VcpkgInstallTask>(name) {
        description = taskDescription
        group = "native"
        val root = layout.projectDirectory.dir(folder)
        val manifest = root.file("vcpkg.json")
        val configuration = root.file("vcpkg-configuration.json")
        val tripletFile = root.file("triplets/$triplet.cmake")
        manifestRoot.set(root)
        manifestFile.set(manifest)
        configurationFile.set(configuration)
        this.tripletFile.set(tripletFile)
        tripletFolder.set(root.dir("triplets"))
        if (root.dir("ports").asFile.isDirectory) overlayPorts.set(root.dir("ports"))
        tripletName.set(triplet)
        sentinelFile.set("bin/heif.dll")
        val key = cacheKey(manifest.asFile, configuration.asFile, tripletFile.asFile)
        installRoot.set(buildCache.map { it.dir("$kind/$key/installed") })
    }

val buildHeifNatives = registerVcpkgBuild(
    name = "buildHeifNatives",
    folder = "native/vcpkg",
    triplet = "x64-windows-photopher",
    kind = "natives",
    taskDescription = "Builds the decode-only libheif and libde265 DLLs with vcpkg (cached outside build/).",
)

val buildHeicMakerNatives = registerVcpkgBuild(
    name = "buildHeicMakerNatives",
    folder = "native/heic-maker",
    triplet = "x64-windows-photopher-maker",
    kind = "heic-maker",
    taskDescription = "Development only: builds libheif with the kvazaar HEVC encoder for the fixture maker.",
)

// The installed trees, for the jextract tasks and the fixture maker (they depend on the build tasks through these providers).
extra["heifInstalled"] = buildHeifNatives.map { it.installRoot.get().dir(it.tripletName.get()) }
extra["heicMakerInstalled"] = buildHeicMakerNatives.map { it.installRoot.get().dir(it.tripletName.get()) }
extra["buildCacheDir"] = buildCache

val heifBin: Provider<Directory> = buildHeifNatives.map { it.installRoot.get().dir("${it.tripletName.get()}/bin") }
val heifShare: Provider<Directory> = buildHeifNatives.map { it.installRoot.get().dir("${it.tripletName.get()}/share") }

/** The files both editions ship. */
fun CopySpec.standardNatives() {
    from(provider { zipTree(sqliteJdbcJar.singleFile) }) {
        include("org/sqlite/native/Windows/x86_64/sqlitejdbc.dll")
        eachFile { path = name } // flatten
        includeEmptyDirs = false
    }
    from(provider { zipTree(jnaJar.singleFile) }) {
        include("com/sun/jna/win32-x86-64/jnidispatch.dll")
        eachFile { path = name }
        includeEmptyDirs = false
    }
    // Every DLL vcpkg built, not a fixed pair: an encoder or codec DLL that crept in must show up
    // in the file set check instead of being filtered out here.
    from(heifBin) {
        include("*.dll")
    }
}

val prepareNativesStandard = tasks.register<Sync>("prepareNativesStandard") {
    description = "Collects the native libraries every edition ships into build/natives/standard."
    into(layout.buildDirectory.dir("natives/standard"))
    standardNatives()
}

// The LGPL libraries' licence texts travel with the app (copied into the installed licences folder).
tasks.register<Sync>("prepareNativeLicences") {
    description = "Collects the libheif and libde265 licence texts into build/natives-licences."
    into(layout.buildDirectory.dir("natives-licences"))
    from(heifShare.map { it.file("libheif/copyright") }) { rename { "libheif-COPYING.txt" } }
    from(heifShare.map { it.file("libde265/copyright") }) { rename { "libde265-COPYING.txt" } }
}
prepareNativesStandard { finalizedBy("prepareNativeLicences") }

tasks.register<Sync>("prepareNativesAi") {
    description = "Collects the AI edition's native libraries into build/natives/ai."
    into(layout.buildDirectory.dir("natives/ai"))
    standardNatives()
    from(provider { zipTree(onnxRuntimeJar.singleFile) }) {
        include("ai/onnxruntime/native/win-x64/*")
        eachFile { path = name }
        includeEmptyDirs = false
    }
}

// The AI edition's CLIP image encoder: exported once by tools/clip-export into the cache, then pinned by SHA-256.
tasks.register<photopher.build.VerifyModelTask>("prepareModel") {
    description = "Checks the cached CLIP image encoder against its pinned checksum."
    group = "native"
    modelFile.set(buildCache.map { it.file("models/clip-vit-b32-image-int8.onnx") })
    partsFile.set(layout.projectDirectory.file("licences/bundled-parts.json"))
}
