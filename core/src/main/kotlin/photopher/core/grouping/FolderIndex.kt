package photopher.core.grouping

import photopher.core.library.FolderNode
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.PathKey
import photopher.core.place.TrackedFolderId
import photopher.core.place.covers
import java.time.LocalDateTime

/**
 * The folder rules worked out once for one [snapshot]: which tracked folders are top-level tiles, the folder tree
 * from the rows' parent links, each folder's own photos in the fixed photo order, and each folder's photo count and
 * collage including everything below it. Levels are then read from it cheaply.
 *
 * Immutable after construction, so it can be shared between threads.
 */
internal class FolderIndex(val snapshot: LibrarySnapshot, private val nameOrder: Comparator<String>) {
    private val folders: Map<FolderId, FolderNode> = snapshot.folders
    private val children = HashMap<FolderId, MutableList<FolderNode>>()
    private val ownPhotos = HashMap<FolderId, List<OrderedPhoto>>()
    private val photoCount = HashMap<FolderId, Int>()
    private val collage = HashMap<FolderId, List<OrderedPhoto>>()

    /** The root folder row of each top-level tracked folder, with that tracked folder. */
    private val topLevelRoots: Map<FolderId, TrackedFolder>

    init {
        topLevelRoots = findTopLevelRoots()
        for (node in folders.values) {
            val parent = node.parent
            // A top-level tracked folder's root is never a child of another group, even when a folder row links it
            // there (a folder between them became hidden after it was walked): each photo shows once.
            if (parent != null && parent in folders && node.id !in topLevelRoots) children.getOrPut(parent) { mutableListOf() }.add(node)
        }
        val byFolder = HashMap<FolderId, MutableList<OrderedPhoto>>()
        for (photo in snapshot.photos.values) {
            val folder = folders[photo.folder] ?: continue
            byFolder.getOrPut(folder.id) { mutableListOf() }.add(OrderedPhoto(photo, folder))
        }
        for ((id, photos) in byFolder) ownPhotos[id] = photos.sortedWith(PHOTO_ORDER)
        addUpTree()
    }

    /** The top level: one tile per top-level tracked folder that holds photos, named by its friendly name. */
    fun topLevel(): GroupLevel {
        val tiles = topLevelRoots.mapNotNull { (rootId, tracked) ->
            val root = folders.getValue(rootId)
            if (countOf(root) == 0) null else tileFrom(root, tracked.name)
        }
        return GroupLevel(sortTiles(tiles), emptyList())
    }

    /** The key of [tracked]'s top-level tile, or null when it has none (see [Grouping.topLevelKeyOf]). */
    fun topLevelKeyOf(tracked: TrackedFolderId): GroupKey? {
        val (rootId, folder) = topLevelRoots.entries.firstOrNull { it.value.id == tracked } ?: return null
        val root = folders.getValue(rootId)
        return if (countOf(root) == 0) null else tileFrom(root, folder.name).tile.key
    }

    /** The level of [folderId], or null when it is not a level (see [Grouping.level]). */
    fun folderLevel(folderId: FolderId): GroupLevel? {
        val folder = folders[folderId] ?: return null
        val path = pathTo(folder) ?: return null
        val tiles = visibleChildren(folder).map { tileFrom(it, realNameOf(it)) }
        return GroupLevel(sortTiles(tiles), ownOf(folder).map { it.summary.id }, path, folder.path)
    }

    /** The real names from the top-level root down to [folderId], or null when no top-level root is above it. */
    fun realNamesDownTo(folderId: FolderId): List<String>? {
        val folder = folders[folderId] ?: return null
        return ancestryOf(folder)?.map(::realNameOf)
    }

    // ---- Paths and chains ----

    /**
     * The path parts from the top-level tile down to [folder], or null when [folder] is not a level: it is under no
     * top-level tile, it or a folder above it holds no photos at any depth, or it lies inside a chain.
     */
    private fun pathTo(folder: FolderNode): List<PathPart>? {
        val above = ancestryOf(folder) ?: return null
        val tracked = topLevelRoots.getValue(above.first().id)
        val parts = mutableListOf<PathPart>()
        var index = 0
        while (true) {
            if (countOf(above[index]) == 0) return null
            val start = index
            val names = mutableListOf(if (start == 0) tracked.name else realNameOf(above[start]))
            while (isChainLink(above[index])) {
                // The chain goes on past the folder asked for, so that folder is inside it and not a level.
                if (index == above.lastIndex) return null
                val next = visibleChildren(above[index]).single()
                if (next.id != above[index + 1].id) return null
                index++
                names += realNameOf(above[index])
            }
            parts += PathPart(names.joinToString(CHAIN_JOINER), GroupKey.Folder(above[index].id))
            if (index == above.lastIndex) return parts
            index++
        }
    }

    /** The folders from a top-level root down to [folder], both included; null when no top-level root is above it. */
    private fun ancestryOf(folder: FolderNode): List<FolderNode>? {
        val chain = ArrayDeque<FolderNode>()
        var current: FolderNode? = folder
        // A parent link loop can't come from the catalog, but must not hang the UI: stop after every folder was seen.
        var steps = 0
        while (current != null && steps <= folders.size) {
            chain.addFirst(current)
            if (current.id in topLevelRoots) return chain.toList()
            current = current.parent?.let { folders[it] }
            steps++
        }
        return null
    }

    /** True when the chain goes on through [folder]: it has no photos of its own and exactly one sub-folder with photos. */
    private fun isChainLink(folder: FolderNode): Boolean = ownOf(folder).isEmpty() && visibleChildren(folder).size == 1

    /** The tile for the group starting at [start], combined with the chain below it; [firstName] names [start]. */
    private fun tileFrom(start: FolderNode, firstName: String): PlacedTile {
        val names = mutableListOf(firstName)
        var end = start
        while (isChainLink(end)) {
            end = visibleChildren(end).single()
            names += realNameOf(end)
        }
        val tile = GroupTile(
            key = GroupKey.Folder(end.id),
            name = names.joinToString(CHAIN_JOINER),
            photoCount = countOf(start),
            collage = collage[start.id].orEmpty().map { it.summary.id },
            place = end.path,
        )
        return PlacedTile(tile, end)
    }

    /** A tile with the folder it opens, kept for the tie-breaks of the tile order. */
    private class PlacedTile(val tile: GroupTile, val opens: FolderNode)

    /** A to Z by name; equal names by exact text, then the opened folder's path key, drive and row ID. */
    private fun sortTiles(tiles: List<PlacedTile>): List<GroupTile> {
        val order = Comparator<PlacedTile> { a, b -> nameOrder.compare(a.tile.name, b.tile.name) }
            .thenComparing { a, b -> a.tile.name.compareTo(b.tile.name) }
            .thenComparing { a, b -> a.opens.pathKey.value.compareTo(b.opens.pathKey.value) }
            .thenComparing { a, b -> a.opens.drive.value.compareTo(b.opens.drive.value) }
            .thenComparingLong { it.opens.id.value }
        return tiles.sortedWith(order).map { it.tile }
    }

    private fun visibleChildren(folder: FolderNode): List<FolderNode> =
        children[folder.id].orEmpty().filter { countOf(it) > 0 }

    private fun ownOf(folder: FolderNode): List<OrderedPhoto> = ownPhotos[folder.id].orEmpty()

    private fun countOf(folder: FolderNode): Int = photoCount[folder.id] ?: 0

    // ---- Counts and collages up the tree ----

    /**
     * Works out every folder's count and collage, children before parents. The four newest photos of a group are
     * among the four newest of its own photos and of each sub-folder's collage, so each folder looks only at those.
     */
    private fun addUpTree() {
        val roots = folders.values.filter { it.parent == null || it.parent !in folders || it.id in topLevelRoots }
        val topDown = ArrayList<FolderNode>(folders.size)
        val seen = HashSet<FolderId>()
        val stack = ArrayDeque(roots)
        while (stack.isNotEmpty()) {
            val node = stack.removeLast()
            if (!seen.add(node.id)) continue
            topDown += node
            children[node.id]?.let { stack.addAll(it) }
        }
        for (node in topDown.asReversed()) {
            val below = children[node.id].orEmpty()
            val own = ownOf(node)
            photoCount[node.id] = own.size + below.sumOf { photoCount[it.id] ?: 0 }
            val candidates = own.take(COLLAGE_SIZE) + below.flatMap { collage[it.id].orEmpty() }
            collage[node.id] = candidates.sortedWith(PHOTO_ORDER).take(COLLAGE_SIZE)
        }
    }

    // ---- Which tracked folders are top-level tiles ----

    private fun findTopLevelRoots(): Map<FolderId, TrackedFolder> {
        val tracked = snapshot.trackedFolders
        val rowByPlace = HashMap<Pair<DriveIdentity, PathKey>, FolderNode>()
        for (node in folders.values) rowByPlace[node.drive to node.pathKey] = node
        val roots = LinkedHashMap<FolderId, TrackedFolder>()
        for (folder in tracked) {
            if (!isTopLevel(folder, tracked)) continue
            val root = rowByPlace[folder.drive to folder.pathKey] ?: continue
            roots[root.id] = folder
        }
        return roots
    }

    /**
     * A tracked folder is a top-level tile unless another tracked folder surrounds it and the outer one's walk
     * reaches it. A flag saying "reached by the outer walk" only counts while a tracked folder still surrounds it.
     */
    private fun isTopLevel(folder: TrackedFolder, tracked: List<TrackedFolder>): Boolean =
        !folder.reachedByOuter || tracked.none {
            it.id != folder.id && it.drive == folder.drive && it.pathKey != folder.pathKey && it.pathKey.covers(folder.pathKey)
        }

    /** A photo with its folder, with the full path key worked out once for sorting. */
    private class OrderedPhoto(val summary: PhotoSummary, val folder: FolderNode) {
        val fullPathKey: String = folder.pathKey.value + separatorOf(folder.path) + summary.nameKey.value
    }

    private companion object {
        const val COLLAGE_SIZE = 4

        /** What joins the folder names of a combined chain: "Scans › Family". */
        const val CHAIN_JOINER = " › "

        fun separatorOf(path: String): Char = if ('\\' in path) '\\' else '/'

        /** A folder's own name: the last part of its path. */
        fun realNameOf(folder: FolderNode): String {
            val separator = separatorOf(folder.path)
            return folder.path.trimEnd(separator).substringAfterLast(separator)
        }

        /**
         * Photos are ordered by exact date taken, newest first; photos with no date come after all dated ones; ties
         * go to the full path key A to Z (plain comparison, no language rules), then drive identity, then photo ID.
         */
        val PHOTO_ORDER: Comparator<OrderedPhoto> = Comparator<OrderedPhoto> { a, b ->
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
    }
}
