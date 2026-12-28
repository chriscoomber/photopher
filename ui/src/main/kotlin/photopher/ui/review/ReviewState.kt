package photopher.ui.review

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.ports.SaveResult
import photopher.core.ports.TargetSize
import photopher.services.photo.ImageResult
import photopher.services.review.ImageMarks
import photopher.services.review.LeftOutFolder
import photopher.services.review.LeftOutItem
import photopher.services.review.LeftOutReview
import photopher.services.review.Mark
import photopher.ui.nav.Section
import photopher.ui.photo.PictureConverter
import photopher.ui.photo.PictureView
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.MessagesState
import photopher.ui.shell.savedOrReport

/**
 * The image in the picture area. [press] counts the presses of **Show** since the screen opened, so the screen can
 * tell a new press on the same row (it brings the row into view again).
 */
data class ShownImage(val item: LeftOutItem, val picture: PictureView, val press: Int)

/**
 * The state holder of Images left out: the list, the one image shown, and the user's marks.
 *
 * The list is read each time [section] turns to it, and again for each new library [snapshot] while it is open (the old
 * list stays meanwhile). Images marked during the visit keep their rows, with what they were marked as; leaving forgets
 * the marks, the list and the image shown, and cancels any read still going, but never a save. No image is opened until
 * [show]; one is read to fit [viewTarget] (the screen's size), so resizing the window needs no new read.
 *
 * A mark or undo changes the list only once it is saved through [marks]. When it can't be (a full disk, or any other
 * failure) the list stays as it was and [reportProblem] is told. A press is ignored while its image or folder is being
 * saved, and when it is the second of a double-click, which could otherwise land on the Undo that has just appeared or
 * on another row that has moved there. A mark on the image that a message in [messages] says was
 * taken out removes that message.
 *
 * Main thread only: its methods are called from the UI and [scope] runs on the main thread. An image that can't be read
 * is shown as damaged. Unexpected failures to read (a catalog read that throws) are not caught: they reach [scope]'s
 * handling of uncaught failures, as in the photo view.
 */
class ReviewState(
    section: StateFlow<Section>,
    snapshot: StateFlow<LibrarySnapshot>,
    private val review: LeftOutReview,
    private val marks: ImageMarks,
    private val messages: MessagesState,
    private val converter: PictureConverter,
    private val viewTarget: TargetSize,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) {
    private val listState = MutableStateFlow<LeftOutList>(LeftOutList.Loading)
    private val shownState = MutableStateFlow<ShownImage?>(null)
    private var reading: Job? = null
    private var presses = 0

    /** The list as last read, without the marks; null until read. */
    private var folders: List<LeftOutFolder>? = null

    /** The marks of this visit. A new visit has a new one, so a late save of an earlier visit changes nothing here. */
    private var visit = VisitMarks()
    private val doublePress = DoublePressGuard(scope)

    /** Counted up to have the list read again although the library hasn't changed. */
    private val rereads = MutableStateFlow(0)

    /** The list to draw. */
    val list: StateFlow<LeftOutList> get() = listState

    /** The image in the picture area; null until **Show** is first pressed. */
    val shown: StateFlow<ShownImage?> get() = shownState

    init {
        scope.launch {
            section.collectLatest { now ->
                clear()
                if (now == Section.LEFT_OUT) combine(snapshot, rereads) { _, _ -> }.conflate().collect { readList() }
            }
        }
    }

    /** Shows [item] in place of the image shown now, if any, and cancels that one's read if it is still going. */
    fun show(item: LeftOutItem) {
        reading?.cancel()
        val loading = ShownImage(item, PictureView.Loading, ++presses)
        shownState.value = loading
        reading = scope.launch {
            val picture = when (val result = review.show(item.id, viewTarget)) {
                is ImageResult.Loaded -> PictureView.Shown(converter.toBitmap(result.picture))
                ImageResult.Damaged -> PictureView.Damaged
            }
            shownState.value = loading.copy(picture = picture)
        }
    }

    /** **It's a photo** on the row of [id]. */
    fun markPhoto(id: PhotoId) = markRow(id) { marks.markPhoto(id) }

    /** **Not a photo** on the row of [id]. */
    fun markNotPhoto(id: PhotoId) = markRow(id) { marks.markNotPhotos(listOf(id)) }

    /** **Undo** on the marked row of [id]. */
    fun undo(id: PhotoId) {
        val mark = visit.ofRow(id) ?: return
        save(mark.images, "undo a mark", { marks.undo(mark) }) { visit, _ -> visit.putRow(id, null) }
    }

    /** **None of these are photos** on the heading of [folder]: marks the images listed in it that still wait. */
    fun markFolder(folder: FolderId) {
        val group = (listState.value as? LeftOutList.Loaded)?.groups?.find { it.folder.id == folder }?.takeIf { it.canMarkAll } ?: return
        val waiting = group.rows.filter { it.mark == RowMark.None && it.item.id !in visit.saving }.map { it.item.id }
        saveMark(waiting, { marks.markNotPhotos(waiting) }) { visit, mark -> visit.putFolder(folder, mark) }
    }

    /** **Undo** on the heading of [folder]: every image its button marked waits again. */
    fun undoFolder(folder: FolderId) {
        val mark = visit.ofFolder(folder) ?: return
        save(mark.images, "undo a mark", { marks.undo(mark) }) { visit, _ -> visit.putFolder(folder, null) }
    }

    private fun markRow(id: PhotoId, mark: suspend () -> SaveResult<Mark>) {
        if (visit.ofRow(id) == null) saveMark(listOf(id), mark) { visit, made -> visit.putRow(id, made) }
    }

    private fun saveMark(ids: List<PhotoId>, mark: suspend () -> SaveResult<Mark>, note: (VisitMarks, Mark) -> Unit) =
        save(ids, "mark an image", mark) { visit, made ->
            note(visit, made)
            messages.imagesMarked(made.images)
        }

    /** Runs [write] for a press about the images [ids], and once it is saved, [note]s it in the visit it was made in. */
    private fun <T : Any> save(ids: Collection<PhotoId>, what: String, write: suspend () -> SaveResult<T>, note: (VisitMarks, T) -> Unit) {
        val visit = visit
        if (ids.isEmpty() || ids.any { it in visit.saving } || !doublePress.accepts()) return
        visit.saving += ids
        scope.launch {
            try {
                savedOrReport(what, reportProblem, write)?.let { note(visit, it) }
            } finally {
                visit.saving -= ids.toSet()
            }
            publish()
            // The rows are no longer kept for the save: one whose image has gone meanwhile must go too.
            rereads.update { it + 1 }
        }
    }

    private suspend fun readList() {
        do {
            val keep = visit.keep
            folders = review.leftOut(keep)
            // An image marked during the read may be missing from it.
        } while (!keep.containsAll(visit.keep))
        publish()
    }

    private fun publish() {
        val folders = folders ?: return
        listState.value = visit.over(folders)
        val shown = shownState.value ?: return
        if (folders.none { folder -> folder.images.any { it.id == shown.item.id } }) dropShown()
    }

    private fun dropShown() {
        reading?.cancel()
        shownState.value = null
    }

    private fun clear() {
        dropShown()
        presses = 0
        visit = VisitMarks()
        folders = null
        listState.value = LeftOutList.Loading
    }
}
