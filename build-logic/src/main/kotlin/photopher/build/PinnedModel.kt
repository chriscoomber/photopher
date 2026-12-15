package photopher.build

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/** The rule behind `prepareModel`: the cached model must exist and match the SHA-256 pinned in the curated list. */
object PinnedModelRule {
    const val ADVICE = "CLIP image encoder missing or changed: see tools/clip-export/README.md"

    /** Null when [file] exists and its SHA-256 equals [pinnedSha256]; otherwise the reason the build fails. */
    fun problem(file: File, pinnedSha256: String?): String? = when {
        !file.isFile -> "$ADVICE (no file at $file)"
        pinnedSha256 == null || !pinnedSha256.equals(file.sha256(), ignoreCase = true) -> ADVICE
        else -> null
    }
}

/**
 * Checks the exported CLIP image encoder in the local build cache against its pin in
 * `licences/bundled-parts.json`. Its output is that cached file itself (never copied), so tasks
 * that take `prepareModel`'s outputs bundle the verified file.
 */
abstract class VerifyModelTask : DefaultTask() {
    /** The cached model file. */
    @get:OutputFile abstract val modelFile: RegularFileProperty

    /** The curated list that holds the pin. */
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val partsFile: RegularFileProperty

    @TaskAction
    fun verify() {
        val file = modelFile.get().asFile
        val parts = LicenceFiles.bundledParts(partsFile.get().asFile.readText())
        val pin = parts.firstOrNull { it.path == "models/${file.name}" }?.sha256
        PinnedModelRule.problem(file, pin)?.let { throw GradleException(it) }
    }
}
