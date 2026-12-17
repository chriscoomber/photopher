package photopher.build

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Builds the Compose resources folder the module is compiled with: a copy of [sourceResources] plus
 * a `values-en-rXA` folder holding the [PseudoStrings] twin of `values/strings.xml`.
 *
 * A copy is needed because the resources plugin's custom directory replaces the default one. It must
 * feed the main resources (not a test-only folder), because the generated resource accessors list every
 * language folder at build time.
 */
abstract class GeneratePseudoStringsTask : DefaultTask() {
    /** The module's own `composeResources` folder (holds `values/strings.xml`). */
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val sourceResources: DirectoryProperty

    /** The folder to fill; the whole folder is replaced on each run. */
    @get:OutputDirectory abstract val outputResources: DirectoryProperty

    @TaskAction
    fun generate() {
        val source = sourceResources.get().asFile
        val target = outputResources.get().asFile
        target.deleteRecursively()
        source.copyRecursively(target)
        val pseudoFolder = target.resolve(PSEUDO_FOLDER).apply { mkdirs() }
        val strings = source.resolve("values/strings.xml").readText()
        pseudoFolder.resolve("strings.xml").writeText(PseudoStrings.transformFile(strings))
    }

    companion object {
        /** Language tag en-XA in the resource folder's region-qualifier form. */
        const val PSEUDO_FOLDER = "values-en-rXA"
    }
}
