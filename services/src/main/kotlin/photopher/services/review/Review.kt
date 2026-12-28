package photopher.services.review

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import photopher.core.grouping.Grouping
import photopher.core.grouping.NameOrder
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.ports.CatalogReader
import photopher.core.ports.LeftOutImage
import photopher.core.ports.TargetSize
import photopher.services.photo.ImageResult
import photopher.services.photo.PictureReader
import java.util.Locale

/** One left-out image in the list. */
data class LeftOutItem(val id: PhotoId, val fileName: String)

/**
 * A folder that directly holds left-out images: its [heading] ("Pictures › WhatsApp › Sent"), its full [place] and its
 * [images] in the order shown, never empty.
 */
data class LeftOutFolder(val id: FolderId, val heading: String, val place: String, val images: List<LeftOutItem>)

/** The images left out of the photos, for the user to look at. */
interface LeftOutReview {
    /**
     * Every present left-out image under the folder that directly holds it, folders A to Z by heading and images A to
     * Z by file name. The images [keep] are listed as well, in the places they would have, even when they no longer
     * wait: those the user has just marked. Read from the catalog at each call; opens no image. An unexpected failure
     * is thrown.
     */
    suspend fun leftOut(keep: Set<PhotoId> = emptySet()): List<LeftOutFolder>

    /**
     * The picture of image [id] as its file is now, upright and scaled to [target], stored nowhere. An unexpected
     * failure is thrown.
     */
    suspend fun show(id: PhotoId, target: TargetSize): ImageResult
}

/**
 * The review of left-out images: lists them from the catalog, headed as the folder groups of the library's [snapshot]
 * are named, and reads one on request. Keeps nothing between calls. Sorting runs on [cpu], so a long list never holds
 * up the UI thread.
 */
class Review(
    private val catalog: CatalogReader,
    private val snapshot: StateFlow<LibrarySnapshot>,
    private val grouping: Grouping,
    locale: Locale,
    private val pictures: PictureReader,
    private val cpu: CoroutineDispatcher,
) : LeftOutReview {
    private val nameOrder = NameOrder.forLocale(locale)

    override suspend fun leftOut(keep: Set<PhotoId>): List<LeftOutFolder> {
        val images = catalog.leftOutImages(also = keep)
        return withContext(cpu) { listed(images, snapshot.value) }
    }

    override suspend fun show(id: PhotoId, target: TargetSize): ImageResult = pictures.read(id, target).result

    private fun listed(images: List<LeftOutImage>, library: LibrarySnapshot): List<LeftOutFolder> =
        images.groupBy { it.folder }
            .map { (folder, held) ->
                val place = held.first().location.folderPath
                // A folder under no group can only be one the snapshot hasn't caught up with: its own name will do.
                Headed(grouping.folderHeading(library, folder) ?: listOf(ownNameOf(place)), folder, place, held)
            }
            .sortedWith(folderOrder)
            .map { LeftOutFolder(it.folder, it.names.joinToString(Grouping.NAME_JOINER), it.place, itemsOf(it.images)) }

    private class Headed(val names: List<String>, val folder: FolderId, val place: String, val images: List<LeftOutImage>)

    /** Heading by heading part, so a folder's sub-folders come right after it; equal headings by place. */
    private val folderOrder = Comparator<Headed> { a, b -> compareParts(a.names, b.names) }
        .thenComparing { a, b -> a.place.compareTo(b.place) }
        .thenComparingLong { it.folder.value }

    private fun compareParts(a: List<String>, b: List<String>): Int =
        a.zip(b).firstNotNullOfOrNull { (left, right) -> nameOrder.compare(left, right).takeIf { it != 0 } } ?: a.size.compareTo(b.size)

    private fun itemsOf(images: List<LeftOutImage>): List<LeftOutItem> =
        images.map { LeftOutItem(it.id, it.location.fileName) }
            .sortedWith(Comparator<LeftOutItem> { a, b -> nameOrder.compare(a.fileName, b.fileName) }.thenBy { it.fileName })

    private fun ownNameOf(place: String): String = place.trimEnd('\\', '/').substringAfterLast('\\').substringAfterLast('/')
}
