package photopher.ui.albums

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.ui.nav.Section

/** An album as its screen shows it: its [name] and its photos in their order. */
data class AlbumView(val id: AlbumId, val name: String, val photos: List<PhotoId>)

/**
 * The albums as the screens show them, worked out on [cpu] from each new library [snapshot]: the [list] for the side bar and
 * the add-a-photo dialog, and the [open] album while the user is in one ([section]).
 *
 * It only reads the in-memory snapshot, so nothing expected can fail; an exception is a bug and reaches [scope]'s
 * handling of uncaught failures.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AlbumsState(
    snapshot: StateFlow<LibrarySnapshot>,
    section: StateFlow<Section>,
    grouping: Grouping,
    cpu: CoroutineDispatcher,
    scope: CoroutineScope,
) {
    /** Every album, A to Z, with the photos shown in it. */
    val list: StateFlow<List<Album>> = snapshot
        .mapLatest { library -> withContext(cpu) { grouping.albums(library) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** The album the user is in; null elsewhere, and for the moment until it is worked out or, just made, is in the library. */
    val open: StateFlow<AlbumView?> = combine(snapshot, section) { library, place -> library to place }
        .mapLatest { (library, place) ->
            val album = (place as? Section.Album)?.let { library.albums[it.id] }
            album?.let { withContext(cpu) { AlbumView(it.id, it.name, grouping.albumPhotos(library, it.id).orEmpty()) } }
        }
        .stateIn(scope, SharingStarted.Eagerly, null)
}
