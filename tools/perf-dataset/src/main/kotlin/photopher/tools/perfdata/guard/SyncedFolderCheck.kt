package photopher.tools.perfdata.guard

import photopher.core.place.PathKeyPolicy
import photopher.platform.files.RawAttributeReader
import photopher.platform.files.RawAttributesResult
import photopher.platform.files.WindowsFileAttributes
import java.nio.file.Path

/**
 * Finds out whether a folder is kept in sync with an online service: it lies inside a OneDrive folder named by
 * the environment, or it (or a folder above it) carries cloud tags or recall attributes. Blocking; reads
 * attributes only. A folder whose attributes cannot be read is passed over.
 */
internal class SyncedFolderCheck(
    private val attributes: RawAttributeReader,
    private val environment: (String) -> String?,
    private val keys: PathKeyPolicy,
    private val forms: (Path) -> List<Path>,
) {
    /** The refusal for [target] (given and resolved forms in [targetForms]), or null when nothing says it is synced. */
    fun check(target: Path, targetForms: List<Path>): Refusal.SyncedFolder? {
        for (variable in ONE_DRIVE_VARIABLES) {
            val folder = environment(variable)?.takeIf { it.isNotBlank() } ?: continue
            val folderForms = forms(Path.of(folder).toAbsolutePath().normalize())
            if (targetForms.any { t -> folderForms.any { f -> PathContainment.isInside(keys, t, f) } }) {
                return Refusal.SyncedFolder("inside $variable: $folder")
            }
        }
        return cloudEvidence(target)?.let { Refusal.SyncedFolder("$it is kept in sync with an online service") }
    }

    /** The first folder from [target] upwards that carries cloud tags or recall attributes. */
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
        val ONE_DRIVE_VARIABLES = listOf("OneDrive", "OneDriveConsumer", "OneDriveCommercial")
    }
}

/** Path containment on separator boundaries, by the platform's path keys, so `D:\perf` does not contain `D:\perfx`. */
internal object PathContainment {
    /** True when [path] is [folder] or inside it. */
    fun isInside(keys: PathKeyPolicy, path: Path, folder: Path): Boolean {
        val p = keys.keyOf(path.toString()).value.trimEnd('\\', '/')
        val f = keys.keyOf(folder.toString()).value.trimEnd('\\', '/')
        return p == f || p.startsWith(f + "\\") || p.startsWith("$f/")
    }
}
