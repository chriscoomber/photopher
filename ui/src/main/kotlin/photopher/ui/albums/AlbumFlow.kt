package photopher.ui.albums

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.album.PhotosPut
import photopher.core.photo.PhotoId
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules
import photopher.core.work.LockState
import photopher.services.album.AlbumChanges
import photopher.ui.dialogs.NameBoxState
import photopher.ui.nav.NavState
import photopher.ui.nav.Section
import photopher.ui.select.SelectFlow
import photopher.ui.shell.ActionMessage
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.InputGate
import photopher.ui.shell.MessagesState
import photopher.ui.shell.savedOrReport

/**
 * Making, renaming and deleting albums and adding the open photo or the photos selected to one, from the button to the message:
 * - **+ New album** in the side bar opens the new-album dialog; making the album goes to it;
 * - **Add to album…** in the photo view opens the list of [albums]. Choosing one adds the photo; **New album…** there
 *   leads to the new-album dialog, and the album is made with the photo in it, in one save. She stays on the photo, and a
 *   message in [messages] says where it went, with an **Undo** ([undo]);
 * - **Add to album…** while selecting does the same for every photo ticked in [selecting]. Once they are saved, selecting stops
 *   and the message says how many were added and how many were there already; its **Undo** also brings the selection back.
 *   Until then, and when it can't be saved or is cancelled, she is still selecting;
 * - **Rename album** opens the name box with the album's name in it. There is no message: the name changes in front of her;
 * - **Delete album** asks first, as it has no undo. Then she is in My photos where she last was, and a message says so.
 *
 * Taking a photo out of an album is the photo view's, which moves on to the next photo.
 *
 * A dialog closes before its change is saved. Nothing opens during a lock, while a dialog is open or while a change is
 * being saved (a new album's name is not in the list until then).
 *
 * Opening the list and leaving a dialog put something else under the pointer, so [doublePress] is held after each: the
 * second click of a double-click neither chooses an album nor presses a button the dialog had covered. The same goes for
 * asking whether to delete an album, so a double-click can't answer it. One gap is left on purpose: among the images left
 * out, the second click could press a **Show** the dialog had covered. That only shows the image larger, and closing the gap
 * would swallow presses of someone marking one image after another quickly.
 *
 * Errors: a full disk or any other failure to save changes nothing on screen and is told to [reportProblem] once; an Undo's
 * message then stays, so it can be tried again.
 *
 * Main thread only: its methods are called from the UI and [scope] runs on the main thread.
 */
class AlbumFlow(
    private val changes: AlbumChanges,
    private val albums: StateFlow<List<Album>>,
    private val nav: NavState,
    private val messages: MessagesState,
    private val selecting: SelectFlow,
    private val doublePress: DoublePressGuard,
    private val lockState: StateFlow<LockState>,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) {
    private val dialogState = MutableStateFlow<AlbumDialog?>(null)
    private var saving = false

    /** The dialog open now, or null. */
    val dialog: StateFlow<AlbumDialog?> get() = dialogState

    /** **+ New album** in the side bar. */
    fun newAlbum() {
        if (canOpen()) dialogState.value = nameDialog(adding = null)
    }

    /** **Add to album…** on the photo [id]. Does nothing once another photo is open, as it is for a moment after a step. */
    fun addPhoto(id: PhotoId) {
        if (nav.photo.value?.photo == id) openList(PhotosToAdd.Open(id))
    }

    /** **Add to album…** while selecting, for every photo ticked. Does nothing while none is. */
    fun addSelection() {
        val ticked = selecting.photos.value.orEmpty()
        if (ticked.isNotEmpty()) openList(PhotosToAdd.Selected(ticked))
    }

    private fun openList(what: PhotosToAdd) {
        if (!canOpen() || !doublePress.accepts()) return
        val choices = albums.value.map { AlbumChoice(it.id, it.name, it.photos.size, holdsThem = it.photos.containsAll(what.photos)) }
        dialogState.value = AlbumDialog.AddPhotos(what, choices)
    }

    /** An album of the list: adds the photos to it. Does nothing for one that already holds them all. */
    fun choose(album: AlbumChoice) {
        val open = dialogState.value as? AlbumDialog.AddPhotos ?: return
        if (album.holdsThem || !doublePress.accepts()) return
        dialogState.value = null
        save("add photos to an album", { changes.add(album.id, open.what.photos) }) { put ->
            wereAdded(open.what, album.id, album.name, put)
        }
    }

    /** **New album…** in the list: on to naming the album the photos will go into. */
    fun newAlbumFromList() {
        val open = dialogState.value as? AlbumDialog.AddPhotos ?: return
        if (doublePress.accepts()) dialogState.value = nameDialog(open.what)
    }

    /** [what] is saved in [album]: says so, and ends selecting. When every photo had gone meanwhile, nothing happened. */
    private fun wereAdded(what: PhotosToAdd, album: AlbumId, name: String, put: PhotosPut) {
        if (put.added.isEmpty()) return
        val message = when (what) {
            is PhotosToAdd.Open -> ActionMessage.AddedToAlbum(name, AlbumPlace(album, what.photo))
            is PhotosToAdd.Selected -> {
                // Including a photo ticked while it was being saved: Undo must not lose it.
                val selection = selecting.finish() ?: what.photos
                ActionMessage.SelectionAdded(name, album, put.added, put.alreadyIn.size, selection)
            }
        }
        messages.showAction(message)
    }

    /** **Rename album** on the album [id]. Does nothing for one that is not in the library (just made, for a moment). */
    fun rename(id: AlbumId) = openAbout(id) { album ->
        val others = albums.value.filter { it.id != id }.map { it.name }
        AlbumDialog.Rename(id, NameBoxState(album.name) { NameRules.checkAlbumName(it, others) })
    }

    /** **Delete album** on the album [id]: asks first. Does nothing for one that is not in the library. */
    fun delete(id: AlbumId) = openAbout(id) { AlbumDialog.Delete(id, it.name, it.photos.size) }

    /** The dialog's main button: **Make album**, **Rename** or **Delete album**. Does nothing while it is greyed out. */
    fun confirm() {
        when (val open = dialogState.value) {
            is AlbumDialog.NameIt -> make(open)
            is AlbumDialog.Rename -> rename(open)
            is AlbumDialog.Delete -> delete(open)
            is AlbumDialog.AddPhotos, null -> Unit
        }
    }

    private fun make(open: AlbumDialog.NameIt) {
        val name = open.name.confirmedName() ?: return
        close()
        val adding = open.adding
        save("make an album", { changes.make(name, adding?.photos.orEmpty()) }) { made ->
            if (adding == null) nav.goToAlbum(made.id) else wereAdded(adding, made.id, made.name, PhotosPut(made.photos, emptySet()))
        }
    }

    private fun rename(open: AlbumDialog.Rename) {
        val name = open.name.confirmedName() ?: return
        close()
        save("rename an album", { changes.rename(open.album, name) }) {}
    }

    private fun delete(open: AlbumDialog.Delete) {
        if (!doublePress.accepts()) return
        dialogState.value = null
        save("delete an album", { changes.delete(open.album) }) {
            // Unless she has gone elsewhere while it was being saved.
            if (nav.section.value == Section.Album(open.album)) nav.goToMyPhotos()
            messages.showAction(ActionMessage.AlbumDeleted(open.name, open.photoCount))
        }
    }

    /** **Cancel** or Escape in any of the dialogs: nothing is changed, also when a name was asked for from the list. */
    fun dismiss() {
        if (dialogState.value != null) close()
    }

    /**
     * **Undo** on [message]: the photo leaves that album only, wherever the user is now, and the message goes. The album stays.
     * Ignored while a change is being saved and for the second press of a double-click.
     */
    fun undo(message: ActionMessage.AddedToAlbum) {
        if (saving || !doublePress.accepts()) return
        save("undo adding a photo to an album", { changes.undoAdd(message.place.album, setOf(message.place.photo)) }) { messages.dismissAction(message) }
    }

    /**
     * **Undo** on [message]: the photos it added leave that album, those that were in it before stay, and the selection is back,
     * in My photos when she is somewhere without selecting. Ignored as the other [undo] is.
     */
    fun undo(message: ActionMessage.SelectionAdded) {
        if (saving || !doublePress.accepts()) return
        save("undo adding photos to an album", { changes.undoAdd(message.album, message.added) }) {
            messages.dismissAction(message)
            selecting.bringBack(message.selection)
        }
    }

    private fun openAbout(id: AlbumId, dialog: (Album) -> AlbumDialog) {
        val album = albums.value.find { it.id == id } ?: return
        if (canOpen() && doublePress.accepts()) dialogState.value = dialog(album)
    }

    private fun canOpen(): Boolean = dialogState.value == null && !saving && InputGate.allows(lockState.value)

    private fun nameDialog(adding: PhotosToAdd?): AlbumDialog.NameIt {
        val names = albums.value.map { it.name }
        return AlbumDialog.NameIt(NameBoxState("") { NameRules.checkAlbumName(it, names) }, adding)
    }

    private fun close() {
        dialogState.value = null
        // Starts holding; whether this press counted as one of its own makes no difference to closing.
        doublePress.accepts()
    }

    private fun <T : Any> save(what: String, change: suspend () -> SaveResult<T>, then: (T) -> Unit) {
        saving = true
        scope.launch {
            try {
                savedOrReport(what, reportProblem, change)?.let(then)
            } finally {
                saving = false
            }
        }
    }
}
