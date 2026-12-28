package photopher.core.grouping

import photopher.core.library.FolderNode
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import java.time.LocalDateTime

/** How many photos a tile's collage shows at most. */
internal const val COLLAGE_SIZE = 4

/** A photo with its folder, with the full path key worked out once for sorting. */
internal class OrderedPhoto(val summary: PhotoSummary, val folder: FolderNode) {
    val fullPathKey: String = folder.pathKey.value + separatorOf(folder.path) + summary.nameKey.value
}

/** The separator the full path [path] is written with. */
internal fun separatorOf(path: String): Char = if ('\\' in path) '\\' else '/'

/**
 * The one photo order used everywhere: by exact date taken, newest first; photos with no date after all dated ones;
 * ties by the full path key A to Z (plain comparison, no language rules), then drive identity, then photo ID.
 */
internal val PHOTO_ORDER: Comparator<OrderedPhoto> = Comparator<OrderedPhoto> { a, b ->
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

/** Every photo of this snapshot in the [PHOTO_ORDER]. A photo whose folder row is missing (a bug) is left out. */
internal fun LibrarySnapshot.photosInOrder(): List<OrderedPhoto> =
    photos.values.mapNotNull { photo -> folders[photo.folder]?.let { OrderedPhoto(photo, it) } }.sortedWith(PHOTO_ORDER)
