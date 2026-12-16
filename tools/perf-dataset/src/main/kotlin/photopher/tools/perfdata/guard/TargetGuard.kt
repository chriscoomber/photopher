package photopher.tools.perfdata.guard

import photopher.core.place.PathKeyPolicy
import photopher.core.place.UnchangedPathKeys
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.platform.files.RawAttributeReader
import photopher.platform.files.RawAttributesResult
import photopher.platform.files.WindowsFileAttributes
import photopher.tools.perfdata.files.ManifestFile
import photopher.tools.perfdata.files.MarkerFile
import java.nio.file.Files
import java.nio.file.Path

/** Why a target folder may not be used. */
sealed interface Refusal {
    /** The target is the repository or inside it. */
    data class InsideRepository(val repoRoot: Path) : Refusal

    /** The target holds the repository. */
    data class ContainsRepository(val repoRoot: Path) : Refusal

    /** The folder already holds other files; at most 10 names, sorted. */
    data class HoldsOtherFiles(val names: List<String>) : Refusal

    /** The folder is kept in sync with an online service; [evidence] says how that was seen. */
    data class SyncedFolder(val evidence: String) : Refusal

    /** The target is a file. */
    data object NotAFolder : Refusal
}

/**
 * Refuses targets the generator must not write to, before anything is written. Blocking; reads names and
 * attributes only. The target is compared in the form given and in its resolved form (links, substituted
 * names followed), so a way round the check through a junction, link or short name is also refused.
 *
 * Known misses: a `subst` drive is not followed (`toRealPath` leaves it as it is, checked by hand), nor are Google
 * Drive for desktop's streamed drive and Dropbox installs that do not use the cloud files API. Pick a plain local folder.
 */
class TargetGuard(
    repoRoot: Path,
    private val attributes: RawAttributeReader,
    private val environment: (String) -> String?,
) {
    private val keys: PathKeyPolicy = if (System.getProperty("os.name").startsWith("Windows")) UpperCaseUtf16PathKeys else UnchangedPathKeys
    private val repository = repoRoot.toAbsolutePath().normalize()
    private val repositoryForms = forms(repository)

    /** Null when [target] may be used. */
    fun check(target: Path): Refusal? {
        val given = target.toAbsolutePath().normalize()
        val targetForms = forms(given)
        if (targetForms.any { t -> repositoryForms.any { r -> isInside(t, r) } }) return Refusal.InsideRepository(repository)
        if (targetForms.any { t -> repositoryForms.any { r -> isInside(r, t) } }) return Refusal.ContainsRepository(repository)
        if (Files.exists(given) && !Files.isDirectory(given)) return Refusal.NotAFolder
        if (Files.isDirectory(given)) {
            val others = Files.list(given).use { stream -> stream.map { it.fileName.toString() }.filter { it !in ALLOWED_NAMES }.sorted().limit(10).toList() }
            if (others.isNotEmpty()) return Refusal.HoldsOtherFiles(others)
        }
        for (variable in ONE_DRIVE_VARIABLES) {
            val folder = environment(variable)?.takeIf { it.isNotBlank() } ?: continue
            val folderForms = forms(Path.of(folder).toAbsolutePath().normalize())
            if (targetForms.any { t -> folderForms.any { f -> isInside(t, f) } }) return Refusal.SyncedFolder("inside $variable: $folder")
        }
        return cloudEvidence(given)?.let { Refusal.SyncedFolder("$it is kept in sync with an online service") }
    }

    /** The given path and its resolved form: the deepest existing ancestor made real, then the missing names put back. */
    private fun forms(path: Path): List<Path> {
        var existing: Path? = path
        val missing = ArrayDeque<Path>()
        while (existing != null && !Files.exists(existing)) {
            existing.fileName?.let { missing.addFirst(it) }
            existing = existing.parent
        }
        val resolved = try {
            existing?.toRealPath()?.let { real -> missing.fold(real) { acc, name -> acc.resolve(name) } }?.normalize()
        } catch (_: java.io.IOException) {
            null
        }
        return listOfNotNull(path, resolved).distinct()
    }

    /** True when [path] is [folder] or inside it, on separator boundaries. */
    private fun isInside(path: Path, folder: Path): Boolean {
        val p = keys.keyOf(path.toString()).value.trimEnd('\\', '/')
        val f = keys.keyOf(folder.toString()).value.trimEnd('\\', '/')
        return p == f || p.startsWith(f + "\\") || p.startsWith("$f/")
    }

    /** The first folder from the target upwards that carries cloud tags or recall attributes; folders that cannot be read are passed over. */
    private fun cloudEvidence(target: Path): Path? {
        var at: Path? = target
        while (at != null) {
            val result = attributes.read(at)
            if (result is RawAttributesResult.Found) {
                val raw = result.raw
                val recall = WindowsFileAttributes.RECALL_ON_OPEN or WindowsFileAttributes.RECALL_ON_DATA_ACCESS
                if (WindowsFileAttributes.isCloudTag(raw.reparseTag) || (raw.attributeBits and recall) != 0) return at
            }
            at = at.parent
        }
        return null
    }

    private companion object {
        val ALLOWED_NAMES = setOf(MarkerFile.NAME, "${MarkerFile.NAME}.tmp", ManifestFile.NAME, "library", "runs")
        val ONE_DRIVE_VARIABLES = listOf("OneDrive", "OneDriveConsumer", "OneDriveCommercial")
    }
}
