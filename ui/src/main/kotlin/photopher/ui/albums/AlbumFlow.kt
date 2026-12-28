package photopher.ui.albums

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.photo.PhotoId
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules
import photopher.core.work.LockState
import photopher.services.album.AlbumChanges
import photopher.ui.dialogs.NameBoxState
import photopher.ui.nav.NavState
import photopher.ui.nav.Section
import photopher.ui.shell.ActionMessage
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.InputGate
import photopher.ui.shell.MessagesState
import photopher.ui.shell.savedOrReport

/**
 * Making, renaming and deleting albums and adding the open photo to one, from the button to the message:
 * - **+ New album** in the side bar opens the new-album dialog; making the album goes to it;
 * - **Add to album…** in the photo view opens the list of [albums]. Choosing one adds the photo; **New album…** there
 *   leads to the new-album dialog, and the album is made with the photo in it, in one save. She stays on the photo, and a
 *   message in [messages] says where it went, with an **Undo** ([undo]);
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
        if (canOpen()) dialogState.value = nameDialog(photo = null)
    }

    /** **Add to album…** on the photo [id]. Does nothing once another photo is open, as it is for a moment after a step. */
    fun addPhoto(id: PhotoId) {
        if (nav.photo.value?.photo != id || !canOpen() || !doublePress.accepts()) return
        dialogState.value = AlbumDialog.AddPhoto(id, albums.value.map { AlbumChoice(it.id, it.name, it.photos.size, holdsIt = id in it.photos) })
    }

    /** An album of the list: adds the photo to it. Does nothing for one that already holds it. */
    fun choose(album: AlbumChoice) {
        val open = dialogState.value as? AlbumDialog.AddPhoto ?: return
        if (album.holdsIt || !doublePress.accepts()) return
        dialogState.value = null
        val place = AlbumPlace(album.id, open.photo)
        save("add a photo to an album", { changes.add(place) }) { added ->
            if (added) messages.showAction(ActionMessage.AddedToAlbum(album.name, place))
        }
    }

    /** **New album…** in the list: on to naming the album the photo will go into. */
    fun newAlbumForPhoto() {
        val open = dialogState.value as? AlbumDialog.AddPhoto ?: return
        if (doublePress.accepts()) dialogState.value = nameDialog(open.photo)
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
            is AlbumDialog.AddPhoto, null -> Unit
        }
    }

    private fun make(open: AlbumDialog.NameIt) {
        val name = open.name.confirmedName() ?: return
        close()
        save("make an album", { changes.make(name, open.photo) }) { made ->
            when {
                open.photo == null -> nav.goToAlbum(made.id)
                open.photo in made.photos -> messages.showAction(ActionMessage.AddedToAlbum(made.name, AlbumPlace(made.id, open.photo)))
            }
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
        save("undo adding a photo to an album", { changes.undoAdd(message.place) }) { messages.dismissAction(message) }
    }

    private fun openAbout(id: AlbumId, dialog: (Album) -> AlbumDialog) {
        val album = albums.value.find { it.id == id } ?: return
        if (canOpen() && doublePress.accepts()) dialogState.value = dialog(album)
    }

    private fun canOpen(): Boolean = dialogState.value == null && !saving && InputGate.allows(lockState.value)

    private fun nameDialog(photo: PhotoId?): AlbumDialog.NameIt {
        val names = albums.value.map { it.name }
        return AlbumDialog.NameIt(NameBoxState("") { NameRules.checkAlbumName(it, names) }, photo)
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
