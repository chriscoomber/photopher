package photopher.build

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.File
import javax.inject.Inject

/**
 * Generates Java 25 foreign-function bindings for a C header with jextract. Only the listed
 * functions, structs and constants are generated, so the bindings stay small and reviewable.
 *
 * The jextract folder comes from the `JEXTRACT_HOME` environment variable, else from
 * [fallbackHome] (a folder in the local build cache). Generated code lives under `build/` and is
 * not first-party code.
 */
abstract class JextractTask @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val headerFile: RegularFileProperty
    @get:InputDirectory @get:PathSensitive(PathSensitivity.NONE) abstract val includeDir: DirectoryProperty
    @get:Input abstract val targetPackage: Property<String>
    @get:Input abstract val headerClassName: Property<String>
    @get:Input abstract val functions: ListProperty<String>
    @get:Input abstract val structs: ListProperty<String>
    @get:Input abstract val constants: ListProperty<String>

    /** Where to look for jextract when `JEXTRACT_HOME` is not set. */
    @get:Input abstract val fallbackHome: Property<String>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val home = System.getenv("JEXTRACT_HOME")?.takeIf { it.isNotBlank() }?.let(::File) ?: File(fallbackHome.get())
        val script = File(home, "bin/jextract.bat")
        if (!script.isFile) throw GradleException("jextract for JDK 25 not found: set JEXTRACT_HOME")
        val output = outputDir.get().asFile
        output.deleteRecursively()
        val args = mutableListOf(
            "cmd", "/c", script.absolutePath,
            "--output", output.absolutePath,
            "--target-package", targetPackage.get(),
            "--header-class-name", headerClassName.get(),
            "-I", includeDir.get().asFile.absolutePath,
        )
        functions.get().forEach { args += listOf("--include-function", it) }
        structs.get().forEach { args += listOf("--include-struct", it) }
        constants.get().forEach { args += listOf("--include-constant", it) }
        args += headerFile.get().asFile.absolutePath
        exec.exec { commandLine(args) }
    }
}
