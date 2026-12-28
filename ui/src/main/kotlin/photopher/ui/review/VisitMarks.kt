package photopher.ui.review

import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.place.FolderId
import photopher.services.review.LeftOutFolder
import photopher.services.review.Mark

/**
 * What the user has marked during one visit to Images left out, with what each Undo needs. Forgotten with the visit.
 * Main thread only.
 */
internal class VisitMarks {
    private val rows = mutableMapOf<PhotoId, Mark>()
    private val folders = mutableMapOf<FolderId, Mark>()

    /** The images a mark or an undo is being saved for now. */
    val saving = mutableSetOf<PhotoId>()

    /** The images whose rows must stay on screen although they may no longer wait. */
    val keep: Set<PhotoId> get() = rows.keys + folders.values.flatMap { it.images } + saving

    fun ofRow(id: PhotoId): Mark? = rows[id]
    fun ofFolder(id: FolderId): Mark? = folders[id]

    /** Notes [mark], or that there is none any more; one that changed nothing is none. */
    fun putRow(id: PhotoId, mark: Mark?) = rows.putOrRemove(id, mark)

    /** As [putRow], for the button of a whole folder. */
    fun putFolder(id: FolderId, mark: Mark?) = folders.putOrRemove(id, mark)

    /** [list] with what was marked in it. */
    fun over(list: List<LeftOutFolder>): LeftOutList.Loaded {
        val withFolder = folders.values.flatMapTo(HashSet()) { it.images }
        return LeftOutList.Loaded(
            list.map { folder ->
                LeftOutGroup(folder, folder.images.map { LeftOutRow(it, markOf(it.id, withFolder)) }, folders[folder.id]?.images?.size)
            },
        )
    }

    private fun markOf(id: PhotoId, withFolder: Set<PhotoId>): RowMark = when {
        id in withFolder -> RowMark.WithFolder
        else -> when (rows[id]?.choices?.single()?.now) {
            null -> RowMark.None
            Verdict.PHOTO -> RowMark.Photo
            else -> RowMark.NotPhoto
        }
    }

    private fun <K> MutableMap<K, Mark>.putOrRemove(key: K, mark: Mark?) {
        if (mark == null || mark.images.isEmpty()) remove(key) else put(key, mark)
    }
}
