package photopher.services.scan

import photopher.core.photo.PhotoId
import photopher.core.place.TrackedFolderId
import photopher.core.scan.WalkFindings
import java.nio.file.Path

/**
 * Collects, per root, what the walk found for missing marking: the folders it listed with their files compared,
 * the present rows it did not find, and the folders whose rows must be kept because they could not be listed.
 * Thread-safe: the walker and the readers add to it from different coroutines.
 */
internal class PresenceFindings {
    private class Root(val path: Path) {
        val listed = HashSet<String>()
        val notFound = HashSet<PhotoId>()
        val keep = ArrayList<String>()
    }

    private val lock = Any()
    private val roots = LinkedHashMap<TrackedFolderId, Root>()

    private fun of(root: ScanRoot): Root = roots.getOrPut(root.trackedFolder) { Root(root.path) }

    /**
     * [folder] was listed and its supported files compared with the catalog. A folder with no supported local
     * file is never reported, so every present row in it counts as not found.
     */
    fun listed(root: ScanRoot, folder: Path) = synchronized(lock) { of(root).listed += folder.toString() }

    /** The present row [id] has no file at its place. */
    fun notFound(root: ScanRoot, id: PhotoId) = synchronized(lock) { of(root).notFound += id }

    /** [folder] could not be listed: the rows under it stay as they are. */
    fun keep(root: ScanRoot, folder: Path) = synchronized(lock) { of(root).keep += folder.toString() }

    /** Makes sure [root] has findings, even when nothing in it was listed. */
    fun started(root: ScanRoot) = synchronized(lock) { of(root); Unit }

    /** Each root's findings so far. */
    fun all(): Map<TrackedFolderId, WalkFindings> = synchronized(lock) {
        roots.mapValues { (_, r) -> WalkFindings(r.path.toString(), r.listed.toSet(), r.notFound.toSet(), r.keep.toList()) }
    }
}
