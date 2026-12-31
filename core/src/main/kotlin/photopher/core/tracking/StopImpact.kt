package photopher.core.tracking

import photopher.core.album.AlbumId
import photopher.core.library.LibrarySnapshot
import photopher.core.library.TrackedFolder

/**
 * What the user would lose by stopping to use [folder], to warn her first. It speaks only of what she can see: missing photos and
 * choices about missing images are forgotten too, but never counted or mentioned.
 */
data class StopImpact(
    val folder: TrackedFolder,
    /** The chosen folder around it whose photos include all of its own: then nothing below is lost. Null when it is on its own. */
    val stillInside: TrackedFolder?,
    /** How many of the photos that would go are in at least one album, each counted once. */
    val photosInAlbums: Int,
    /** The albums those photos are in. */
    val albums: Set<AlbumId>,
    /** She has said of an image that would go that it is, or is not, a photo. */
    val forgetsChoices: Boolean,
    /** The chosen folders right inside it, whose photos stay (see [StopPlan.staying]). */
    val staying: List<TrackedFolder>,
) {
    companion object {
        /** The impact of [plan] on [library]; [forgetsChoices] is what the catalog says, as the library doesn't hold the choices. */
        fun of(plan: StopPlan, library: LibrarySnapshot, forgetsChoices: Boolean): StopImpact {
            val going = library.folders.values.filter { it.drive == plan.stopped.drive && plan.forgets(it.pathKey) }.mapTo(HashSet()) { it.id }
            val lost = library.albums.values
                .associate { album -> album.id to album.photos.filter { library.photos[it]?.folder in going } }
                .filterValues { it.isNotEmpty() }
            return StopImpact(plan.stopped, plan.stillInside, lost.values.flatten().toSet().size, lost.keys, forgetsChoices, plan.staying)
        }
    }
}
