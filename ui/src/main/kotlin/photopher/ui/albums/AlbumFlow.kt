package photopher.ui.albums

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import photopher.core.album.Album
import photopher.core.album.AlbumPlace
import photopher.core.photo.PhotoId
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules
import photopher.core.work.LockState
import photopher.services.album.AlbumChanges
import photopher.ui.dialogs.NameBoxState
import photopher.ui.nav.NavState
import photopher.ui.shell.ActionMessage
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.InputGate
import photopher.ui.shell.MessagesState
import photopher.ui.shell.savedOrReport

/**
 * Making an album and adding the open photo to one, from the button to the message:
 * - **+ New album** in the side bar opens the new-album dialog; making the album goes to it;
 * - **Add to album…** in the photo view opens the list of [albums]. Choosing one adds the photo; **New album…** there
 *   leads to the new-album dialog, and the album is made with the photo in it, in one save. She stays on the photo, and a
 *   message in [messages] says where it went, with an **Undo** ([undo]).
 *
 * A dialog closes before its change is saved. Nothing opens during a lock, while a dialog is open or while a change is
 * being saved (a new album's name is not in the list until then).
 *
 * Opening the list and leaving a dialog put something else under the pointer, so [doublePress] is held after each: the
 * second click of a double-click neither chooses an album nor presses a button the dialog had covered.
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

    /** **Make album**. Does nothing while it is greyed out. */
    fun confirm() {
        val open = dialogState.value as? AlbumDialog.NameIt ?: return
        val name = open.name.confirmedName() ?: return
        close()
        save("make an album", { changes.make(name, open.photo) }) { made ->
            when {
                open.photo == null -> nav.goToAlbum(made.id)
                open.photo in made.photos -> messages.showAction(ActionMessage.AddedToAlbum(made.name, AlbumPlace(made.id, open.photo)))
            }
        }
    }

    /** **Cancel** or Escape in either dialog: nothing is made or added, also when the name was asked for from the list. */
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
