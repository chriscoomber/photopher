package photopher.core.grouping

import photopher.core.library.FolderNode
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.place.TrackedFolderId
import photopher.core.place.covers
import photopher.core.tracking.NameRules
import java.text.Collator
import java.time.LocalDateTime
import java.util.Locale

/** One group tile. [collage] holds 1 to 4 photo IDs in collage order. [place] is the folder's full path. */
data class GroupTile(
    val trackedFolder: TrackedFolderId,
    val name: String,
    val photoCount: Int,
    val collage: List<PhotoId>,
    val place: String,
)

/** What one level of My photos shows. At the folder top level [photos] is empty. */
data class GroupLevel(val tiles: List<GroupTile>, val photos: List<PhotoId>)

/**
 * Turns a library snapshot into what My photos shows. Pure and free of I/O; the work is
 * proportional to folders times tracked folders plus photos, so call it on the CPU context.
 * One instance per UI language, because tile names are put in that language's A to Z order.
 *
 * @param nameOrder the order of tile names
 */
class Grouping(private val nameOrder: Comparator<String>) {

    /** The top level shown by Folder: one tile per top-level tracked folder that holds photos. */
    fun folderTopLevel(snapshot: LibrarySnapshot): GroupLevel {
        val tracked = snapshot.trackedFolders
        val tileOfTracked = HashMap<TrackedFolderId, TrackedFolder>()
        for (folder in tracked) tileOfTracked[folder.id] = outermostTile(folder, tracked)

        val tileOfFolder = HashMap<FolderId, TrackedFolder?>()
        for (node in snapshot.folders.values) tileOfFolder[node.id] = tileFor(node, tracked, tileOfTracked)

        val photosByTile = LinkedHashMap<TrackedFolderId, MutableList<OrderedPhoto>>()
        for (photo in snapshot.photos.values) {
            val folder = snapshot.folders[photo.folder] ?: continue
            val tile = tileOfFolder[folder.id] ?: continue
            photosByTile.getOrPut(tile.id) { mutableListOf() }.add(OrderedPhoto(photo, folder))
        }

        val tiles = photosByTile.map { (id, photos) ->
            val tile = tracked.first { it.id == id }
            GroupTile(
                trackedFolder = id,
                name = tile.name,
                photoCount = photos.size,
                collage = photos.sortedWith(PHOTO_ORDER).take(COLLAGE_SIZE).map { it.summary.id },
                place = tile.path,
            )
        }
        val tileOrder = Comparator<GroupTile> { a, b -> nameOrder.compare(a.name, b.name) }
            .thenComparing { a, b -> NameRules.nameKey(a.name).compareTo(NameRules.nameKey(b.name)) }
            .thenComparingLong { it.trackedFolder.value }
        return GroupLevel(tiles.sortedWith(tileOrder), emptyList())
    }

    /** The tracked folder whose tile shows folders covered by [folder]: itself when top level, else the outer one. */
    private fun outermostTile(folder: TrackedFolder, tracked: List<TrackedFolder>): TrackedFolder {
        var current = folder
        while (!isTopLevel(current, tracked)) {
            current = innermostCovering(current, tracked) ?: break
        }
        return current
    }

    /** A flag saying "reached by the outer walk" only counts while a tracked folder still surrounds it. */
    private fun isTopLevel(folder: TrackedFolder, tracked: List<TrackedFolder>): Boolean =
        !folder.reachedByOuter || innermostCovering(folder, tracked) == null

    /** The innermost other tracked folder, on the same drive, that covers [folder]'s place (not equal to it). */
    private fun innermostCovering(folder: TrackedFolder, tracked: List<TrackedFolder>): TrackedFolder? =
        tracked
            .filter { it.id != folder.id && it.drive == folder.drive && it.pathKey != folder.pathKey && it.pathKey.covers(folder.pathKey) }
            .maxByOrNull { it.pathKey.value.length }

    private fun tileFor(
        node: FolderNode,
        tracked: List<TrackedFolder>,
        tileOfTracked: Map<TrackedFolderId, TrackedFolder>,
    ): TrackedFolder? {
        val innermost = tracked
            .filter { it.drive == node.drive && it.pathKey.covers(node.pathKey) }
            .maxByOrNull { it.pathKey.value.length }
            ?: return null
        return tileOfTracked.getValue(innermost.id)
    }

    /** A photo with its folder, with the full path key worked out once for sorting. */
    private class OrderedPhoto(val summary: PhotoSummary, val folder: FolderNode) {
        val fullPathKey: String =
            folder.pathKey.value + (if ('\\' in folder.path) '\\' else '/') + summary.nameKey.value
    }

    companion object {
        private const val COLLAGE_SIZE = 4

        /**
         * Photos are ordered by exact date taken, newest first; photos with no date come after all dated
         * ones; ties go to the full path key A to Z (plain comparison), then drive identity, then photo ID.
         */
        private val PHOTO_ORDER: Comparator<OrderedPhoto> = Comparator<OrderedPhoto> { a, b ->
            val dateA: LocalDateTime? = a.summary.takenAt
            val dateB: LocalDateTime? = b.summary.takenAt
            when {
                dateA != null && dateB == null -> -1
                dateA == null && dateB != null -> 1
                dateA != null && dateB != null -> dateB.compareTo(dateA)
                else -> 0
            }
        }
            .thenComparing { a, b -> a.fullPathKey.compareTo(b.fullPathKey) }
            .thenComparing { a, b -> a.folder.drive.value.compareTo(b.folder.drive.value) }
            .thenComparingLong { it.summary.id.value }

        /** Tile names in the language's A to Z order, ignoring capitals and treating accented letters as near their plain ones. */
        fun nameOrderFor(locale: Locale): Comparator<String> {
            val collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }
            return Comparator { a, b -> collator.compare(a, b) }
        }
    }
}
