package photopher.build

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.File
import javax.inject.Inject

/**
 * Builds the native libraries of one vcpkg manifest folder into a cache folder outside `build/`
 * (so `clean` keeps them). The folder name is a [CacheKey] over the manifest, its registry
 * configuration and the triplet, so changing any of them builds into a fresh folder.
 *
 * The task is up to date when [sentinelFile] already exists inside the installed tree.
 */
abstract class VcpkgInstallTask @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    /** The folder holding `vcpkg.json` and `vcpkg-configuration.json`. */
    @get:Internal abstract val manifestRoot: DirectoryProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val manifestFile: RegularFileProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val configurationFile: RegularFileProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val tripletFile: RegularFileProperty

    /** The folder with the triplet file. */
    @get:Internal abstract val tripletFolder: DirectoryProperty

    /** Optional overlay ports, passed to vcpkg with `--overlay-ports`. */
    @get:Optional @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val overlayPorts: DirectoryProperty

    @get:Input abstract val tripletName: Property<String>

    /** The installed tree's root: `<cache>/<kind>/<key>/installed`. */
    @get:OutputDirectory abstract val installRoot: DirectoryProperty

    /** A file whose presence means the build is done, relative to the triplet folder inside [installRoot]. */
    @get:Input abstract val sentinelFile: Property<String>

    /** The installed tree for the triplet (headers in `include`, DLLs in `bin`). */
    @get:Internal val tripletRoot: File get() = installRoot.get().asFile.resolve(tripletName.get())

    init {
        outputs.upToDateWhen { tripletRoot.resolve(sentinelFile.get()).isFile }
    }

    @TaskAction
    fun install() {
        val root = installRoot.get().asFile
        // vcpkg and the Visual C++ tools fail on paths with spaces or non-ASCII characters.
        if (root.absolutePath.any { it == ' ' || it.code > 127 }) {
            throw GradleException(
                "The native build cache path \"${root.absolutePath}\" has a space or a non-ASCII character, " +
                    "which vcpkg cannot build in. Set photopher.buildCache in ~/.gradle/gradle.properties " +
                    "to a plain path such as C:\\photopher-build.",
            )
        }
        val vcpkgRoot = System.getenv("VCPKG_ROOT")
        val vcpkg = vcpkgRoot?.let { File(it, "vcpkg.exe") }
        if (vcpkg == null || !vcpkg.isFile) {
            throw GradleException("vcpkg not found: install vcpkg and set VCPKG_ROOT")
        }
        val args = mutableListOf(
            vcpkg.absolutePath,
            "install",
            "--x-manifest-root=${manifestRoot.get().asFile.absolutePath}",
            "--overlay-triplets=${tripletFolder.get().asFile.absolutePath}",
            "--triplet=${tripletName.get()}",
            "--x-install-root=${root.absolutePath}",
        )
        if (overlayPorts.isPresent) args += "--overlay-ports=${overlayPorts.get().asFile.absolutePath}"
        root.mkdirs()
        exec.exec {
            commandLine(args)
        }
        if (!tripletRoot.resolve(sentinelFile.get()).isFile) {
            throw GradleException("vcpkg finished but ${sentinelFile.get()} is not in ${tripletRoot.absolutePath}")
        }
    }
}
