package photopher.core.grouping

import photopher.core.library.FolderNode
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import java.io.File
import java.time.LocalDateTime

val testDriveA = DriveIdentity("drive-a")
val testDriveB = DriveIdentity("drive-b")

/** A path under a made-up top folder, written with the platform's separator. */
fun testPath(vararg parts: String): String = File.separator + parts.joinToString(File.separator)

/** A moment in May 2021, for photos whose order by date matters. */
fun takenOn(day: Int, hour: Int = 12, second: Int = 0): LocalDateTime = LocalDateTime.of(2021, 5, day, hour, 0, second)

/**
 * Collects the rows of a snapshot, then builds it. Folder rows are linked to their parent row as the catalog
 * links them: a folder's parent is the row of the folder that holds it, when such a row exists.
 */
class TestLibrary {
    private val photos = linkedMapOf<PhotoId, PhotoSummary>()
    private val folders = linkedMapOf<FolderId, Pair<String, DriveIdentity>>()
    private val tracked = mutableListOf<TrackedFolder>()
    private var version = 1L

    fun tracked(id: Long, path: String, name: String, drive: DriveIdentity = testDriveA, reachedByOuter: Boolean = false) {
        tracked += TrackedFolder(TrackedFolderId(id), drive, path, UpperCaseUtf16PathKeys.keyOf(path), name, reachedByOuter)
    }

    fun folder(id: Long, path: String, drive: DriveIdentity = testDriveA) {
        folders[FolderId(id)] = path to drive
    }

    fun removeFolder(id: Long) {
        folders.remove(FolderId(id))
        photos.values.removeAll { it.folder == FolderId(id) }
    }

    fun photo(id: Long, folder: Long, name: String, takenAt: LocalDateTime? = null, camera: Camera = Camera.NOT_RECORDED) {
        photos[PhotoId(id)] = PhotoSummary(PhotoId(id), FolderId(folder), name, UpperCaseUtf16PathKeys.keyOf(name), takenAt, camera)
    }

    fun removePhoto(id: Long) {
        photos.remove(PhotoId(id))
    }

    /** A new snapshot of what was collected so far, one version on from the last. */
    fun snapshot(): LibrarySnapshot {
        val idByPlace = folders.entries.associate { (id, place) -> place to id }
        val nodes = folders.entries.associate { (id, place) ->
            val (path, drive) = place
            val parentPath = path.substringBeforeLast(File.separatorChar, missingDelimiterValue = "")
            id to FolderNode(id, drive, path, UpperCaseUtf16PathKeys.keyOf(path), idByPlace[parentPath to drive])
        }
        return LibrarySnapshot(version++, LinkedHashMap(photos), nodes, tracked.toList())
    }
}
