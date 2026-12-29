package photopher.core.tracking

import photopher.core.library.TrackedFolder
import photopher.core.place.PathKey
import photopher.core.place.TrackedFolderId
import photopher.core.place.covers

/**
 * The nearest of these tracked folders around [folder] on its drive, whether or not its look goes into [folder]; null when
 * none surrounds it. A folder's reached-by-outer flag always speaks of this one.
 */
fun List<TrackedFolder>.nearestAround(folder: TrackedFolder): TrackedFolder? =
    filter { it.id != folder.id && it.surrounds(folder) }.maxByOrNull { it.pathKey.value.length }

/** The nearest of these tracked folders around [folder], when its look goes into [folder]; null when none does. */
fun List<TrackedFolder>.nearestReaching(folder: TrackedFolder): TrackedFolder? =
    if (folder.reachedByOuter) nearestAround(folder) else null

private fun TrackedFolder.surrounds(other: TrackedFolder): Boolean =
    drive == other.drive && pathKey != other.pathKey && pathKey.covers(other.pathKey, separatorIn(path))

/** The separator the full path [path] is written with, so the answer does not depend on the computer running this. */
private fun separatorIn(path: String): Char = if ('\\' in path) '\\' else '/'

/**
 * What stopping the use of one tracked folder does to the others and to what is known below it. Worked out from the tracked
 * folders alone: each one's flag says whether the look of the nearest folder around it reaches it, so no file is read. Pure.
 *
 * The catalog forgets by this plan and the dialog before it warns by the same one, so what is said is what happens.
 */
class StopPlan private constructor(
    /** The folder that stops being used. */
    val stopped: TrackedFolder,
    /** The nearest folder around [stopped], when its look reaches [stopped]: everything in [stopped] is then still in use. */
    val stillInside: TrackedFolder?,
    /** The tracked folders [stopped] is the nearest one around. */
    private val nextInside: List<TrackedFolder>,
    /** Every tracked folder inside [stopped], however deep. */
    private val allInside: List<TrackedFolder>,
) {
    private val separator = separatorIn(stopped.path)

    /**
     * The tracked folders right inside [stopped] whose photos were shown as part of it and stay: she chose them too. Empty
     * when [stillInside] keeps everything. One that [stopped] never reached is on its own already, so it is not here.
     */
    val staying: List<TrackedFolder> = if (stillInside == null) nextInside.filter { it.reachedByOuter } else emptyList()

    /**
     * The reached-by-outer flags that change, with their new values. The nearest folder around those next inside is now the
     * one around [stopped], and its look reaches them only if it reached [stopped] and [stopped] reached them.
     */
    val flagChanges: Map<TrackedFolderId, Boolean> =
        if (stillInside == null) nextInside.filter { it.reachedByOuter }.associate { it.id to false } else emptyMap()

    /** The raw paths inside [stopped] that other tracked folders keep, for asking the catalog about what goes. */
    val keptPlaces: List<String> get() = allInside.map { it.path }

    /** True when all that is known about the place [key], on the drive of [stopped], is forgotten: no other folder keeps it. */
    fun forgets(key: PathKey): Boolean =
        stillInside == null && stopped.pathKey.covers(key, separator) && allInside.none { it.pathKey.covers(key, separator) }

    companion object {
        /** The plan for stopping [id], one of [tracked]; null when it is not tracked. */
        fun of(id: TrackedFolderId, tracked: List<TrackedFolder>): StopPlan? {
            val stopped = tracked.find { it.id == id } ?: return null
            val inside = tracked.filter { stopped.surrounds(it) }
            return StopPlan(stopped, tracked.nearestReaching(stopped), inside.filter { tracked.nearestAround(it)?.id == id }, inside)
        }
    }
}
