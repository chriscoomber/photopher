package photopher.build

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic")

private fun failWith(title: String, lines: Collection<String>): Nothing =
    throw GradleException("$title\n" + lines.joinToString("\n") { "  - $it" })

internal fun File.sha256(): String =
    inputStream().use { input ->
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(1 shl 16)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        digest.digest().toHex()
    }

/** Fails when a runtime dependency has no licence or none that is allowed. A thin wrapper over [DependencyLicenceRule]. */
abstract class CheckDependencyLicencesTask : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val reportFile: RegularFileProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val normalizerFile: RegularFileProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val allowedSpdxFile: RegularFileProperty

    @TaskAction
    fun check() {
        val lines = DependencyLicenceRule.violations(
            LicenceFiles.licenceReport(reportFile.get().asFile.readText()),
            LicenceFiles.normalizer(normalizerFile.get().asFile.readText()),
            LicenceFiles.allowedSpdx(allowedSpdxFile.get().asFile.readText()),
        )
        if (lines.isNotEmpty()) failWith("Dependencies with a missing or disallowed licence:", lines)
    }
}

/**
 * Checks the curated list of bundled parts: allowed licences, nothing bundled that is not listed
 * (natives, models, image resources), and matching checksums.
 */
abstract class CheckBundledPartsTask : DefaultTask() {
    @get:Input abstract val edition: Property<String>
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val partsFile: RegularFileProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val allowedSpdxFile: RegularFileProperty

    /** The prepared bundled files: `common/` and `windows/` folders, merged at install time. May be absent. */
    @get:Optional @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val bundledFilesDir: DirectoryProperty

    /** The edition's own project output (folders and jars) searched for image resources. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val ownClasspath: ConfigurableFileCollection

    @TaskAction
    fun check() {
        val parts = LicenceFiles.bundledParts(partsFile.get().asFile.readText())
        val edition = edition.get()
        val problems = mutableListOf<String>()
        BundledPartsRules.disallowed(parts, edition, LicenceFiles.allowedSpdx(allowedSpdxFile.get().asFile.readText()))
            .forEach { problems += "${it.path} has the licence ${it.licence}, which is not allowed." }

        val bundledFiles = bundledFiles()
        val bundledPaths = bundledFiles.keys + imageResources()
        BundledPartsRules.unlisted(parts, edition, bundledPaths).sorted()
            .forEach { problems += "$it is bundled but has no curated entry for $edition." }

        parts.filter { edition in it.editions && it.sha256 != null }.forEach { part ->
            val file = bundledFiles[part.path]
            if (file == null) problems += "${part.path} has a checksum but the file is not bundled."
            else if (!file.sha256().equals(part.sha256, ignoreCase = true)) problems += "${part.path} does not match its curated checksum."
        }
        if (problems.isNotEmpty()) failWith("Bundled parts problems:", problems)
    }

    /** `natives/x` or `models/x` mapped to its file, for every file under the bundled-files folder. */
    private fun bundledFiles(): Map<String, File> {
        val root = bundledFilesDir.orNull?.asFile?.takeIf { it.isDirectory } ?: return emptyMap()
        val result = linkedMapOf<String, File>()
        root.walkTopDown().filter { it.isFile }.forEach { file ->
            val relative = file.relativeTo(root).invariantSeparatorsPath.split('/')
            // The first segment is `common` or `windows`; the rest is the path as the app sees it.
            val path = relative.drop(1).joinToString("/")
            val folder = relative.getOrNull(1)
            if (folder == "natives" || folder == "models") result[path] = file
        }
        return result
    }

    private fun imageResources(): Set<String> = buildSet {
        ownClasspath.files.forEach { entry ->
            when {
                entry.isDirectory -> entry.walkTopDown().filter { it.isFile && it.isImage() }
                    .forEach { add("classpath:" + it.relativeTo(entry).invariantSeparatorsPath) }
                entry.isFile && entry.extension.lowercase() == "jar" -> ZipFile(entry).use { zip ->
                    zip.entries().asSequence().filter { !it.isDirectory && it.name.isImage() }
                        .forEach { add("classpath:" + it.name) }
                }
            }
        }
    }

    private fun File.isImage() = extension.lowercase() in IMAGE_EXTENSIONS
    private fun String.isImage() = substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS
}

/** Fails when the shipped native file names differ from the curated `natives/...` entries. */
abstract class CheckNativeFileSetTask : DefaultTask() {
    @get:Input abstract val edition: Property<String>
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val partsFile: RegularFileProperty
    @get:Optional @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val nativesDir: DirectoryProperty

    @TaskAction
    fun check() {
        val expected = LicenceFiles.bundledParts(partsFile.get().asFile.readText())
            .filter { edition.get() in it.editions && it.path.startsWith("natives/") }
            .map { it.path.removePrefix("natives/") }.toSet()
        val actual = nativesDir.orNull?.asFile?.takeIf { it.isDirectory }?.listFiles()?.filter { it.isFile }?.map { it.name }?.toSet()
            ?: emptySet()
        val difference = NativeFileSet.compare(expected, actual)
        if (!difference.matches) {
            failWith(
                "The native files do not match the curated list:",
                difference.missing.sorted().map { "missing: $it" } + difference.extra.sorted().map { "extra: $it" },
            )
        }
    }
}

/** The standard edition must hold no AI part. Takes the facts about its classpath and bundled files. */
abstract class CheckEditionContentsTask : DefaultTask() {
    @get:Input abstract val projectPaths: SetProperty<String>
    @get:Input abstract val artifactGroups: SetProperty<String>
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val runtimeClasspath: ConfigurableFileCollection
    @get:Optional @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val bundledFilesDir: DirectoryProperty

    @TaskAction
    fun check() {
        val classpathNames = buildSet {
            runtimeClasspath.files.forEach { entry ->
                if (entry.isDirectory) entry.walkTopDown().filter { it.isFile }.forEach { add(it.name) }
                else if (entry.isFile && entry.extension.lowercase() == "jar") ZipFile(entry).use { zip ->
                    zip.entries().asSequence().filter { !it.isDirectory }.forEach { add(it.name.substringAfterLast('/')) }
                }
                else add(entry.name)
            }
        }
        val root = bundledFilesDir.orNull?.asFile?.takeIf { it.isDirectory }
        val bundled = root?.walkTopDown()?.filter { it.isFile }?.map { it.relativeTo(root).invariantSeparatorsPath }?.toSet() ?: emptySet()
        val lines = EditionContentsRule.violations(projectPaths.get(), artifactGroups.get(), classpathNames, bundled)
        if (lines.isNotEmpty()) failWith("The standard edition contains AI parts:", lines)
    }
}

/** Fails when a Skiko module on the runtime classpath is not at the catalog's pinned Skiko version. A thin wrapper over [SkikoVersionRule]. */
abstract class CheckSkikoVersionTask : DefaultTask() {
    @get:Input abstract val requests: ListProperty<SkikoRequest>
    @get:Input abstract val pinnedVersion: Property<String>

    @TaskAction
    fun check() {
        val lines = SkikoVersionRule.violations(requests.get(), pinnedVersion.get())
        if (lines.isNotEmpty()) failWith("Skiko is not at the one pinned version:", lines)
    }
}

/** Fails when the root `LICENSE` is not the MIT licence. */
abstract class CheckProjectLicenceTask : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val licenceFile: RegularFileProperty

    @TaskAction
    fun check() {
        if (!ProjectLicenceRule.isMit(licenceFile.get().asFile.readText())) {
            failWith("The project licence is not the MIT licence:", listOf(licenceFile.get().asFile.path))
        }
    }
}

/** Writes `THIRD-PARTY-NOTICES.txt` from the licence report and the curated parts. */
abstract class WriteThirdPartyNoticeTask : DefaultTask() {
    @get:Input abstract val edition: Property<String>
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val reportFile: RegularFileProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val partsFile: RegularFileProperty
    @get:OutputFile abstract val noticeFile: RegularFileProperty

    @TaskAction
    fun write() {
        val text = ThirdPartyNotice.render(
            LicenceFiles.licenceReport(reportFile.get().asFile.readText()),
            LicenceFiles.bundledParts(partsFile.get().asFile.readText()),
            edition.get(),
        )
        noticeFile.get().asFile.apply { parentFile.mkdirs() }.writeText(text)
    }
}
