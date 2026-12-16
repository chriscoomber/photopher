package photopher.services.scan

import photopher.core.place.TrackedFolderId
import java.util.concurrent.ConcurrentHashMap

/**
 * The roots found unreachable part-way through a run. Once a root is in here the walker stops walking it,
 * the readers drop its files and the writer writes nothing more for it. Thread-safe.
 */
internal class GoneRoots {
    private val ids = ConcurrentHashMap.newKeySet<TrackedFolderId>()

    /** Marks [root] gone. */
    fun add(root: ScanRoot) {
        ids.add(root.trackedFolder)
    }

    /** True when [root] has been marked gone; a missing root (the stage-only runs) is never gone. */
    fun has(root: ScanRoot?): Boolean = root != null && root.trackedFolder in ids

    /** Every root marked gone. */
    fun all(): Set<TrackedFolderId> = ids.toSet()
}
