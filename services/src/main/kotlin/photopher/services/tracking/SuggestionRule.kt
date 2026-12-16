package photopher.services.tracking

import photopher.core.place.PathKeyPolicy
import photopher.core.ports.KnownFolder

/**
 * Which known folders may be offered: a folder that is itself a sync root is dropped (only equality counts,
 * so a folder inside a sync root is kept), and two folders at the same place give one suggestion, the first
 * in the order given. Pure.
 */
internal class SuggestionRule(private val pathKeys: PathKeyPolicy) {
    /** [known] in order, without sync roots and without repeats. */
    fun keep(known: List<KnownFolder>, syncRoots: List<java.nio.file.Path>): List<KnownFolder> {
        val syncKeys = syncRoots.map { pathKeys.keyOf(it.toString()) }.toSet()
        val seen = HashSet<photopher.core.place.PathKey>()
        return known.filter { folder ->
            val key = pathKeys.keyOf(folder.path.toString())
            key !in syncKeys && seen.add(key)
        }
    }
}
