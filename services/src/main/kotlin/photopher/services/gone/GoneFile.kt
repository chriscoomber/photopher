package photopher.services.gone

import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.place.ImageLocation
import photopher.core.place.PathKeyPolicy
import photopher.core.place.covers
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.FileSystemPort
import photopher.core.ports.SaveResult
import photopher.core.scan.RootState
import photopher.services.scan.Reachability
import photopher.services.scan.ScanRoot
import java.nio.file.Path

/** What became of an image whose file wasn't there when the user did something with it. */
sealed interface GoneResult {
    /** Its file, called [fileName], has gone, and this call took it out of the library. So whoever called has to tell the user, and nobody else does. */
    data class MarkedMissing(val fileName: String) : GoneResult

    /**
     * It was out of the library already. Whatever took it out (a check, another press, or no longer using its folder) tells the user,
     * so the caller must not.
     */
    data object AlreadyGone : GoneResult

    /** A chosen folder it is in can't be reached now, so nothing is known about the file. Nothing was changed. */
    data object FolderUnreachable : GoneResult

    /** The file is there after all, or it can't be told: another program holds it, or it may not be looked at. Nothing was changed. */
    data object StillThere : GoneResult
}

/** Images whose files turn out to have gone when the user does something that needs them. */
interface GoneFiles {
    /**
     * Makes sure that the file of image [id] has gone, and then takes that one image out of the library, remembered in case the file comes
     * back. Starts no lock and looks at no other image. A full disk changes nothing. An unexpected failure is thrown, with nothing changed.
     */
    suspend fun markGone(id: PhotoId): SaveResult<GoneResult>
}

/**
 * Decides whether an image's file has gone, by attributes only: no file is opened, so one that is stored only online is
 * never downloaded. Such a file counts as gone, and so does one with a link in its place, as in a check of the folders.
 *
 * An image is never taken for gone because its folder can't be reached. Every chosen folder it is in must be reachable, on the drive it was
 * chosen on, both before and after its file is looked for: when a drive goes in between, the file is absent only because the drive is.
 */
class GoneFile(
    private val catalogReader: CatalogReader,
    private val catalogWriter: CatalogWriter,
    private val files: FileSystemPort,
    private val reachability: Reachability,
    private val pathKeys: PathKeyPolicy,
) : GoneFiles {
    override suspend fun markGone(id: PhotoId): SaveResult<GoneResult> {
        val image = catalogReader.image(id)?.takeIf { it.presence == Presence.PRESENT } ?: return SaveResult.Ok(GoneResult.AlreadyGone)
        val location = image.location
        val around = chosenFoldersAround(location)
        if (!allReachable(around)) return SaveResult.Ok(GoneResult.FolderUnreachable)
        if (!hasGone(Path.of(location.folderPath, location.fileName))) return SaveResult.Ok(GoneResult.StillThere)
        if (!allReachable(around)) return SaveResult.Ok(GoneResult.FolderUnreachable)
        return when (val marked = catalogWriter.markFoundGone(id)) {
            is SaveResult.Ok -> SaveResult.Ok(if (marked.value) GoneResult.MarkedMissing(location.fileName) else GoneResult.AlreadyGone)
            SaveResult.DiskFull -> SaveResult.DiskFull
        }
    }

    /** Every chosen folder the image is in, not only the nearest: asking them all can only make it more careful. */
    private suspend fun chosenFoldersAround(location: ImageLocation): List<ScanRoot> {
        val folder = pathKeys.keyOf(location.folderPath)
        return catalogReader.trackedFolders()
            .filter { it.drive == location.drive && it.pathKey.covers(folder) }
            .map { ScanRoot(Path.of(it.path), it.drive, it.id) }
    }

    /** False too when there are none: then she has just stopped using the folder, and its images are on their way out. */
    private suspend fun allReachable(folders: List<ScanRoot>): Boolean =
        folders.isNotEmpty() && folders.all { reachability.probe(it) == RootState.REACHABLE }

    private suspend fun hasGone(file: Path): Boolean = when (val now = files.attributes(file)) {
        is FileResult.Ok -> now.value.onlineOnly || now.value.kind == EntryKind.LINK
        FileResult.Absent -> true
        // It may well be there: only a plain "not there" counts.
        FileResult.NotAllowed, FileResult.Refused, is FileResult.Failed -> false
    }
}
