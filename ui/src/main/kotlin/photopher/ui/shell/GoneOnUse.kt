package photopher.ui.shell

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.photo.PhotoId
import photopher.core.work.LibraryChange
import photopher.services.gone.GoneFiles
import photopher.services.gone.GoneResult
import photopher.ui.nav.NavState
import photopher.ui.nav.OpenPhoto
import photopher.ui.nav.PhotoSource

/**
 * A photo whose file isn't there when the user opens, steps to or copies it. When the file has really gone ([gone] decides) the photo leaves
 * the library; if it is still the open one she is taken back to where she opened it from, out of full window mode too, and a notice says
 * why, with a second one when it was the last of her group. No lock is needed. While a photo she has gone on to is open, she stays on it.
 *
 * Exactly one explanation for each photo: the catalog lets only one of all that may find it gone take it out, and that one tells. When it is this,
 * the end of a check doesn't mention the photo; when a check was first, the message after it does, and nothing is said here.
 *
 * An open photo found gone counts as a press for [doublePress], also when the library has closed the view already: that happens so soon after a
 * click on a tile that the second click of a double-click would land on the photo that has moved into the gap.
 *
 * When the photo can't be taken out (a full disk, or any other failure) [reportProblem] is told and it stays. Main thread only: [scope] runs on the main thread, and
 * the grouping work on [cpu].
 */
class GoneOnUse(
    private val gone: GoneFiles,
    private val nav: NavState,
    private val snapshot: StateFlow<LibrarySnapshot>,
    grouping: Grouping,
    private val messages: MessagesState,
    private val doublePress: DoublePressGuard,
    private val cpu: CoroutineDispatcher,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) {
    private val rule = WentAwayRule(grouping)

    /**
     * There was no file for the photo of [place] when she did [use] with it. True when the photo has gone, now or a moment ago: the caller says nothing, and
     * a photo view still showing it is about to close. False when it stays: it can't be shown or copied now, for another reason.
     *
     * Goes on to its end in the window's own scope when the caller is cancelled, as it is when the library closes the photo view first.
     */
    suspend fun hasGone(place: OpenPhoto, use: PhotoUse): Boolean = scope.async {
        val library = snapshot.value
        when (val result = savedOrReport("take out a photo whose file has gone", reportProblem) { gone.markGone(place.photo) }) {
            is GoneResult.MarkedMissing -> true.also { tell(place, use, result.fileName, library.photos[place.photo], library.version) }
            GoneResult.AlreadyGone -> true
            GoneResult.FolderUnreachable, GoneResult.StillThere, null -> false
        }
    }.await()

    /** [known] is what the library had of the photo before, in its version [versionBefore]; null when it wasn't among the photos any more. */
    private suspend fun tell(place: OpenPhoto, use: PhotoUse, fileName: String, known: PhotoSummary?, versionBefore: Long) {
        val was = nav.whereSheWas(versionBefore)
        // At once: the library may have closed the view by now, and the tiles have moved before the rest is worked out.
        if (was.photo?.photo == place.photo) doublePress.accepts()
        // Before going back, so that going back and both notices come in one step.
        val emptied = known?.let {
            // The library lets go of the photo a moment later, so it is taken out here.
            val now = snapshot.value
            withContext(cpu) { rule.groupEmptied(was, LibraryChange(versionBefore, now.copy(photos = now.photos - it.id), listOf(it))) }
        }
        val album = (place.from as? PhotoSource.Album)?.let { snapshot.value.albums[it.id]?.name }
        nav.closeIfOpen(place.photo)
        messages.addNotice(PhotoFileGoneNotice(fileName, use, album))
        emptied?.let(messages::addNotice)
    }
}
