package photopher.ui.review

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.ports.SaveResult
import photopher.core.ports.TargetSize
import photopher.services.gone.GoneFiles
import photopher.services.gone.GoneResult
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
 * The image in the picture area. With [gone] its file turned out to have gone, and the picture area says so instead; its row goes, and [place] is where
 * it was: how many headings and rows of the list were above it, or above its heading when that goes with it. [press] counts the presses of **Show** since the screen opened, so the screen can
 * tell a new press on the same row (it brings the row into view again).
 */
data class ShownImage(val item: LeftOutItem, val picture: PictureView, val press: Int, val place: Int, val gone: Boolean = false)

/**
 * The state holder of Images left out: the list, the one image shown, and the user's marks.
 *
 * The list is read each time [section] turns to it, and again for each new library [snapshot] while it is open (the old
 * list stays meanwhile). Images marked during the visit keep their rows, with what they were marked as; leaving forgets
 * the marks, the list and the image shown, and cancels any read still going, but never a save. No image is opened until
 * [show]; one is read to fit [viewTarget] (the screen's size), so resizing the window needs no new read.
 *
 * When there is no file for the image to show, [gone] settles it: one whose file has gone leaves the library, and so the list, and the picture area says so
 * until another is shown. That is finished also when she has gone on meanwhile. An image that stays is shown as damaged.
 * As the row goes, the next one's **Show** moves under the pointer, so the second click of a double-click is ignored then.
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
    private val gone: GoneFiles,
    private val marks: ImageMarks,
    private val messages: MessagesState,
    private val doublePress: DoublePressGuard,
    private val converter: PictureConverter,
    private val viewTarget: TargetSize,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) {
    private val listState = MutableStateFlow<LeftOutList>(LeftOutList.Loading)
    private val shownState = MutableStateFlow<ShownImage?>(null)
    private var reading: Job? = null
    private var presses = 0

    /** The press whose image is being found gone, or not, until that is known: its row may go first, and the image shown must not go with it. */
    private var settling: Int? = null

    /** The list as last read, without the marks; null until read. */
    private var folders: List<LeftOutFolder>? = null

    /** The marks of this visit. A new visit has a new one, so a late save of an earlier visit changes nothing here. */
    private var visit = VisitMarks()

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
                if (now == Section.LeftOut) combine(snapshot, rereads) { _, _ -> }.conflate().collect { readList() }
            }
        }
    }

    /**
     * Shows [item] in place of the image shown now, if any, and cancels that one's read if it is still going. Ignored as the second press of
     * a double-click when the image shown is being found gone, or just has been.
     */
    fun show(item: LeftOutItem) {
        if (isSecondPress(item)) return
        reading?.cancel()
        val loading = ShownImage(item, PictureView.Loading, ++presses, placeOf(item.id))
        shownState.value = loading
        reading = scope.launch {
            val answer = when (val result = review.show(item.id, viewTarget)) {
                is ImageResult.Loaded -> loading.copy(picture = PictureView.Shown(converter.toBitmap(result.picture)))
                ImageResult.Damaged -> loading.copy(picture = PictureView.Damaged)
                ImageResult.NotThere -> {
                    settling = loading.press
                    if (hasGone(item.id)) loading.copy(gone = true).also { doublePress.accepts() } else loading.copy(picture = PictureView.Damaged)
                }
            }
            settling = null
            shownState.value = answer
            dropShownWithoutRow()
        }
    }

    /**
     * Whether a press on **Show** of [item] belongs to the press before, whose image has gone. Only then: otherwise quick presses on one row
     * after another all count.
     */
    private fun isSecondPress(item: LeftOutItem): Boolean {
        val shown = shownState.value ?: return false
        if (shown.gone) return doublePress.isHolding
        // Not known yet: its row is still there, or the next one has taken its place.
        return shown.press == settling && (item.id == shown.item.id || !isListed(shown.item.id))
    }

    private fun isListed(id: PhotoId): Boolean = folders.orEmpty().any { folder -> folder.images.any { it.id == id } }

    private fun placeOf(id: PhotoId): Int {
        var above = 0
        for (group in (listState.value as? LeftOutList.Loaded)?.groups.orEmpty()) {
            val row = group.rows.indexOfFirst { it.item.id == id }
            if (row >= 0) return if (group.rows.size == 1) above else above + 1 + row
            above += 1 + group.rows.size
        }
        return above
    }

    private suspend fun hasGone(id: PhotoId): Boolean {
        val result = withContext(NonCancellable) { savedOrReport("take out an image whose file has gone", reportProblem) { gone.markGone(id) } }
        // She may have left, or shown another, in the meantime.
        currentCoroutineContext().ensureActive()
        return result is GoneResult.MarkedMissing || result == GoneResult.AlreadyGone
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
        dropShownWithoutRow()
    }

    /** An image whose row is not in the list any more isn't shown any more, unless it is being found gone or the words say that it has. */
    private fun dropShownWithoutRow() {
        val shown = shownState.value?.takeUnless { it.gone || it.press == settling } ?: return
        if (!isListed(shown.item.id)) dropShown()
    }

    private fun dropShown() {
        reading?.cancel()
        settling = null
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
