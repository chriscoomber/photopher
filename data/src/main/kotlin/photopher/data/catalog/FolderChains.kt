package photopher.data.catalog

import photopher.core.library.FolderNode
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.PathKeyPolicy
import photopher.core.place.PathKey
import photopher.data.catalog.db.CatalogQueries

/**
 * Writes the folder rows an item sits in: every folder from a tracked folder down to the item's folder, each
 * linked to the one above. Used inside the caller's transaction, one instance per transaction.
 *
 * A folder row is put when it is new or when its parent link changed; each folder is handled once per
 * transaction, in the order the chains first reach it, top down.
 */
internal class FolderChains(private val queries: CatalogQueries, private val pathKeys: PathKeyPolicy) {
    private val handled = HashMap<Pair<Long, PathKey>, Long>()
    private val put = LinkedHashMap<Long, FolderNode>()

    /** The folder rows put so far, in the order they were first written. */
    fun foldersPut(): List<FolderNode> = put.values.toList()

    /** Makes sure the chain from [chainFrom] down to [folderPath] is written; returns the ID of [folderPath]'s row. */
    fun ensure(drive: DriveIdentity, driveId: Long, chainFrom: String, folderPath: String): Long {
        val separator = PathText.separatorOf(chainFrom)
        val paths = PathText.chain(chainFrom, folderPath, separator)
        var parentId: Long? = null
        var last = 0L
        for ((index, path) in paths.withIndex()) {
            val key = pathKeys.keyOf(path)
            // A folder already handled in this transaction has its parent link set: only its ID is needed.
            val known = handled[driveId to key]
            if (known != null) {
                last = known
                parentId = known
                continue
            }
            // The chain's first folder takes the row of its own parent when there is one; the others take the row above.
            val desiredParent = if (index == 0) existingParentRow(driveId, chainFrom, separator) else parentId
            last = putFolder(drive, driveId, path, key, desiredParent)
            handled[driveId to key] = last
            parentId = last
        }
        return last
    }

    private fun existingParentRow(driveId: Long, chainFrom: String, separator: Char): Long? {
        val parent = PathText.parentOf(chainFrom, separator) ?: return null
        return queries.folderIdAt(driveId, pathKeys.keyOf(parent).value).executeAsOneOrNull()
    }

    private fun putFolder(drive: DriveIdentity, driveId: Long, path: String, key: PathKey, desiredParent: Long?): Long {
        val existing = queries.folderRowAt(driveId, key.value).executeAsOneOrNull()
        if (existing == null) {
            queries.insertFolderIfAbsent(driveId, path, key.value, desiredParent)
            val id = queries.folderIdAt(driveId, key.value).executeAsOne()
            put[id] = FolderNode(FolderId(id), drive, path, key, desiredParent?.let { FolderId(it) })
            return id
        }
        if (desiredParent != null && existing.parent_id != desiredParent) {
            queries.setFolderParent(desiredParent, existing.id)
            put[existing.id] = FolderNode(FolderId(existing.id), drive, existing.path, PathKey(existing.path_key), FolderId(desiredParent))
        }
        return existing.id
    }
}
