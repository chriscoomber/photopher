package photopher.core.grouping

import photopher.core.library.LibrarySnapshot
import photopher.core.place.TrackedFolderId
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import java.util.concurrent.atomic.AtomicReference

/** What identifies a level of My photos below the top. Later ways of showing photos add their own kinds. */
sealed interface GroupKey {
    /** The level showing one folder: for a combined chain, its last folder. */
    data class Folder(val folder: FolderId) : GroupKey
}

/** One part of the "where am I" path: the words on its button and the level it goes to. A chain is one part. */
data class PathPart(val name: String, val key: GroupKey)

/**
 * One group tile. [key] is the level the tile opens; [name] is what it is called (a chain's parts joined by
 * " › "); [photoCount] counts every photo in the group, sub-groups included; [collage] holds 1 to 4 photo IDs in
 * collage order; [place] is the full path on the computer of the folder it opens.
 */
data class GroupTile(
    val key: GroupKey,
    val name: String,
    val photoCount: Int,
    val collage: List<PhotoId>,
    val place: String,
)

/**
 * What one level of My photos shows: its group [tiles] in A to Z order, then its own [photos] in the fixed photo
 * order. [path] is the parts after "My photos" (empty at the top level); [place] is the full path on the computer
 * of the level's folder (null at the top level).
 */
data class GroupLevel(
    val tiles: List<GroupTile>,
    val photos: List<PhotoId>,
    val path: List<PathPart> = emptyList(),
    val place: String? = null,
) {
    /** The level's own key: the last path part's, or null at the top level. */
    val key: GroupKey? get() = path.lastOrNull()?.key
}

/**
 * Turns a library snapshot into what each level of My photos shows, shown by Folder. Pure and free of I/O.
 *
 * The work that grows with the library is done once per snapshot (the first call for a new snapshot object) and
 * kept for the last snapshot only; reading one level after that costs only as much as the level itself. So call
 * it on the CPU context. Thread-safe: concurrent calls for different snapshots each work out their own.
 *
 * One instance per UI language, because names are put in that language's A to Z order.
 *
 * @param nameOrder the order of tile names, normally a [NameOrder]
 */
class Grouping(private val nameOrder: Comparator<String>) {
    private val lastIndex = AtomicReference<FolderIndex?>(null)

    /** The top level: one tile per top-level tracked folder that holds photos, a combined chain as one tile. */
    fun topLevel(snapshot: LibrarySnapshot): GroupLevel = indexOf(snapshot).topLevel()

    /**
     * The key of tracked folder [tracked]'s tile at the top level (for a combined chain, the chain's last folder),
     * or null when it has no top-level tile: it is reached by an outer tracked folder's walk, holds no photos, or
     * is not in [snapshot].
     */
    fun topLevelKeyOf(snapshot: LibrarySnapshot, tracked: TrackedFolderId): GroupKey? = indexOf(snapshot).topLevelKeyOf(tracked)

    /**
     * The level that [key] opens, or null when it is not a level in [snapshot]: its folder is gone, holds no photos
     * at any depth, lies inside a combined chain, or is under no top-level tile.
     */
    fun level(snapshot: LibrarySnapshot, key: GroupKey): GroupLevel? = when (key) {
        is GroupKey.Folder -> indexOf(snapshot).folderLevel(key.folder)
    }

    /**
     * The deepest key of [place] (path keys from the top down) that is still a level in [snapshot], or null when none
     * is, which means the top level.
     */
    fun nearestExisting(snapshot: LibrarySnapshot, place: List<GroupKey>): GroupKey? =
        place.asReversed().firstOrNull { level(snapshot, it) != null }

    /** The level of [place]'s last key, or of its nearest existing key when that is gone; the top level for an empty place. */
    fun levelOrNearest(snapshot: LibrarySnapshot, place: List<GroupKey>): GroupLevel {
        for (key in place.asReversed()) level(snapshot, key)?.let { return it }
        return topLevel(snapshot)
    }

    /**
     * The photos a photo opened from the level of [key] steps through: the level's own photos, in the order shown,
     * not those of its sub-groups. Empty when [key] is not a level.
     */
    fun photoSequence(snapshot: LibrarySnapshot, key: GroupKey): List<PhotoId> = level(snapshot, key)?.photos.orEmpty()

    /**
     * The real names of the folders from the top-level tracked folder down to [folder], both included: never the
     * tracked folder's name in Photopher, and every part of a combined chain on its own. This is how a photo's
     * folder is named in its details. Null when [folder] is under no top-level group.
     */
    fun folderNames(snapshot: LibrarySnapshot, folder: FolderId): List<String>? = indexOf(snapshot).realNamesDownTo(folder)

    private fun indexOf(snapshot: LibrarySnapshot): FolderIndex {
        lastIndex.get()?.let { if (it.snapshot === snapshot) return it }
        // Snapshots are immutable, so two threads that both miss simply work out the same index.
        return FolderIndex(snapshot, nameOrder).also { lastIndex.set(it) }
    }
}
