package photopher.services.tracking

import photopher.core.place.PathKeyPolicy
import photopher.core.place.PlaceList
import photopher.core.ports.AllowedPlaces
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicReference

/**
 * The allowed places, swapped atomically. Only [Tracking] is given this type; everyone else gets the
 * read-only [AllowedPlaces] port, so "only Tracking writes" is enforced by type. Thread-safe: a reader
 * sees the whole old set or the whole new one, never a mix.
 */
class AllowedPlaceSet(private val pathKeys: PathKeyPolicy) : AllowedPlaces {
    private class Places(val paths: List<Path>, val list: PlaceList)

    private val current = AtomicReference(places(emptyList()))

    private fun places(paths: List<Path>) = Places(paths, PlaceList(paths, pathKeys))

    override fun allows(path: Path): Boolean = current.get().list.allows(path)

    /** Makes [paths] the only allowed places. */
    fun replaceAll(paths: Collection<Path>) {
        current.set(places(paths.toList()))
    }

    /** Allows [paths] as well as the places already allowed. */
    fun add(paths: Collection<Path>) {
        current.updateAndGet { places(it.paths + paths) }
    }
}
