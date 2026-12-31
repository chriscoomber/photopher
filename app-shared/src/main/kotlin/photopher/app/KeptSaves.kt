package photopher.app

import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.place.TrackedFolderId
import photopher.core.ports.SettingsFile
import photopher.core.settings.Settings
import photopher.core.tracking.PickedFolder
import photopher.core.tracking.Suggestion
import photopher.services.album.AlbumChanges
import photopher.services.review.ImageMarks
import photopher.services.review.Mark
import photopher.services.tracking.FolderAdding
import photopher.services.tracking.FolderNaming
import photopher.services.tracking.FolderStopping
import photopher.services.welcome.WelcomeActions
import java.nio.file.Path

/*
 * What the window saves through: each is the service it wraps, with every save kept by UserSaves. They don't use
 * `by`, so a call added to one of these interfaces doesn't compile until someone has decided whether it saves.
 */

/** [inner], with each change finished once asked for. */
internal class KeptAlbumChanges(private val inner: AlbumChanges, private val saves: UserSaves) : AlbumChanges {
    override suspend fun make(name: String, photos: Set<PhotoId>) = saves.keep { inner.make(name, photos) }
    override suspend fun add(album: AlbumId, photos: Set<PhotoId>) = saves.keep { inner.add(album, photos) }
    override suspend fun undoAdd(album: AlbumId, photos: Set<PhotoId>) = saves.keep { inner.undoAdd(album, photos) }
    override suspend fun takeOut(place: AlbumPlace) = saves.keep { inner.takeOut(place) }
    override suspend fun undoTakeOut(place: AlbumPlace) = saves.keep { inner.undoTakeOut(place) }
    override suspend fun rename(id: AlbumId, name: String) = saves.keep { inner.rename(id, name) }
    override suspend fun delete(id: AlbumId) = saves.keep { inner.delete(id) }
}

/** [inner], with each mark and undo finished once asked for. */
internal class KeptImageMarks(private val inner: ImageMarks, private val saves: UserSaves) : ImageMarks {
    override suspend fun markPhoto(id: PhotoId) = saves.keep { inner.markPhoto(id) }
    override suspend fun markNotPhotos(ids: List<PhotoId>) = saves.keep { inner.markNotPhotos(ids) }
    override suspend fun takeOut(id: PhotoId) = saves.keep { inner.takeOut(id) }
    override suspend fun undo(mark: Mark) = saves.keep { inner.undo(mark) }
}

/** [inner], with adding a folder finished once asked for. Checking one saves nothing, so it stops with the window. */
internal class KeptFolderAdding(private val inner: FolderAdding, private val saves: UserSaves) : FolderAdding {
    override suspend fun checkAdd(path: Path) = inner.checkAdd(path)
    override suspend fun add(picked: PickedFolder, name: String) = saves.keep { inner.add(picked, name) }
}

/** [inner], with each new name saved once asked for. */
internal fun keptFolderNaming(inner: FolderNaming, saves: UserSaves) = FolderNaming { id, name -> saves.keep { inner.rename(id, name) } }

/** [inner], with stopping to use a folder finished once asked for. Working out what she would lose saves nothing, so it stops with the window. */
internal class KeptFolderStopping(private val inner: FolderStopping, private val saves: UserSaves) : FolderStopping {
    override suspend fun stopImpact(library: LibrarySnapshot, id: TrackedFolderId) = inner.stopImpact(library, id)
    override suspend fun stop(id: TrackedFolderId) = saves.keep { inner.stop(id) }
}

/** [inner], with Welcome's choice saved once made. */
internal class KeptWelcomeActions(private val inner: WelcomeActions, private val saves: UserSaves) : WelcomeActions {
    override suspend fun complete(chosen: List<Suggestion>) = saves.keep { inner.complete(chosen) }
    override suspend fun skip() = saves.keep { inner.skip() }
}

/** [inner], with each save finished once begun. */
internal class KeptSettingsFile(private val inner: SettingsFile, private val saves: UserSaves) : SettingsFile {
    override suspend fun load() = inner.load()
    override suspend fun save(settings: Settings) = saves.keep { inner.save(settings) }
}
