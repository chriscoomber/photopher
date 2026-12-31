package photopher.ui.photo

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import photopher.core.album.AlbumPlace
import photopher.core.grouping.Grouping
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.TargetSize
import photopher.services.album.AlbumChanges
import photopher.services.photo.CopyResult
import photopher.services.photo.ImageResult
import photopher.services.photo.PhotoFactsSource
import photopher.services.photo.PhotoPictures
import photopher.services.photo.PhotoSharing
import photopher.services.review.ImageMarks
import photopher.ui.nav.NavState
import photopher.ui.nav.OpenPhoto
import photopher.ui.nav.PhotoSource
import photopher.ui.shell.ActionMessage
import photopher.ui.shell.CantCopyReason
import photopher.ui.shell.DoublePressGuard
import photopher.ui.shell.GoneOnUse
import photopher.ui.shell.MessagesState
import photopher.ui.shell.PhotoUse
import photopher.ui.shell.savedOrReport
import java.time.LocalDateTime

/** What the photo area shows. */
sealed interface PictureView {
    /** The picture is still being read and decoded: the grey "Loading…" box. */
    data object Loading : PictureView

    /** The picture, ready to draw. */
    data class Shown(val bitmap: ImageBitmap) : PictureView

    /** The picture can't be shown: the damaged message box. */
    data object Damaged : PictureView
}

/**
 * The details panel's contents: when the photo was taken (null: not known), its folder by real names from the
 * tracked folder down with the folder's full place, the camera, and the file name.
 */
data class PhotoDetailsView(
    val takenAt: LocalDateTime?,
    val folderNames: List<String>,
    val folderPlace: String,
    val camera: Camera,
    val fileName: String,
)

/**
 * Everything the photo view shows for one photo. [path] is the names of the path parts after "My photos" of the level
 * it was opened from, or after "Albums" when it was opened from an album ([inAlbum]), and [groupName] the last of them (for
 * **‹ Back to …**; null at the top level, which is "My photos"); [position] counts from 1 among that level's own or
 * loose photos, or the album's, [count] in all. [details] is null until read.
 */
data class PhotoScreen(
    val photo: PhotoId,
    val groupName: String?,
    val path: List<String>,
    val position: Int,
    val count: Int,
    val picture: PictureView,
    val details: PhotoDetailsView?,
    val inAlbum: Boolean = false,
) {
    /** Previous is greyed out at the first photo. */
    val canGoPrevious: Boolean get() = position > 1

    /** Next is greyed out at the last photo. */
    val canGoNext: Boolean get() = position < count

    /** Copy picture is greyed out for a photo that can't be shown. */
    val canCopy: Boolean get() = picture !is PictureView.Damaged
}

/** What came of a step to the photo beside the open one. */
enum class StepResult {
    /** It is open now. */
    STEPPED,

    /** There is none on that side. */
    AT_END,

    /** There is none on either side. */
    ONLY_PHOTO,

    /** No photo is open, or its place among the others is still being worked out, for a moment. */
    NOT_READY,
}

/** Stepping through the photos the open one was opened from, in the order shown. Main thread only. */
interface PhotoSteps {
    /** Opens the photo before the open one, if there is one. */
    fun previous(): StepResult

    /** Opens the photo after the open one, if there is one. */
    fun next(): StepResult
}

/** Turns a decoded picture into something Compose can draw. */
fun interface PictureConverter {
    /** [picture] as a bitmap. */
    suspend fun toBitmap(picture: RgbaPicture): ImageBitmap
}

/** Converts through Skia on [cpu]: the pixels are copied once into a Skia image. */
class SkiaPictureConverter(private val cpu: CoroutineDispatcher) : PictureConverter {
    override suspend fun toBitmap(picture: RgbaPicture): ImageBitmap = withContext(cpu) {
        val info = ImageInfo(picture.width, picture.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        Image.makeRaster(info, picture.rgba, picture.width * 4).toComposeImageBitmap()
    }
}

/**
 * The photo view's state holder. From the library [snapshot] and the open photo in [nav] it works out, on [cpu], the
 * group's sequence (its own or its loose photos, or an album's, in the order shown), the photo's position and the
 * folder's real names; it asks [pictures] for the picture at [viewTarget] and prefetches the neighbours, and [facts]
 * for the details. A load or read for a photo the user has already left is cancelled, so its result never shows. When
 * a new snapshot no longer has the open photo in its group, the view closes back to the group. When its file has changed ([filesChanged]) it is
 * read again without a sign of loading.
 *
 * When there is no file for the photo opened, stepped to or copied, [gone] settles it: a photo whose file has gone leaves the library, and its view
 * closes with a message. Until that is known the view goes on loading. One that stays is shown as damaged.
 *
 * Copying goes through [sharing] and says how it went in [messages]: copied, or can't be copied (with the reason for
 * a damaged photo). While one copy runs, another is ignored.
 *
 * **Not a photo** takes the photo out through [marks]. Once the new snapshot no longer has it, the view goes on to the
 * next photo of the group, else the one before, else closes; the message with its Undo shows once it is saved. Undo
 * goes back to the photo while the view is still where that took it. When
 * it can't be saved (a full disk, or any other failure) nothing changes and [reportProblem] is told.
 * **Take out of this album** does the same through [albums] for a photo opened from an album, which stays in My photos.
 *
 * Main thread only: its methods are called from the UI and [scope] runs on the main thread. Unexpected failures to
 * read (a catalog read that throws) are not caught: they reach [scope]'s handling of uncaught failures.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PhotoViewState(
    private val nav: NavState,
    private val snapshot: StateFlow<LibrarySnapshot>,
    private val grouping: Grouping,
    private val pictures: PhotoPictures,
    private val facts: PhotoFactsSource,
    private val sharing: PhotoSharing,
    private val gone: GoneOnUse,
    private val marks: ImageMarks,
    private val albums: AlbumChanges,
    private val converter: PictureConverter,
    private val messages: MessagesState,
    private val doublePress: DoublePressGuard,
    private val viewTarget: TargetSize,
    private val cpu: CoroutineDispatcher,
    private val scope: CoroutineScope,
    private val reportProblem: (String) -> Unit = { System.err.println(it) },
) : PhotoSteps {
    /** Where the open photo sits in its group, worked out from one snapshot. */
    private data class Placed(
        val open: OpenPhoto,
        val sequence: List<PhotoId>,
        val groupName: String?,
        val path: List<String>,
        val folderNames: List<String>,
    )

    /** The picture and facts read for one photo. */
    private data class Loaded(val photo: PhotoId, val picture: PictureView, val details: PhotoDetailsView?)

    /**
     * A photo being taken out, of My photos or of the album it was opened from. [putBack] once its Undo is saved: the
     * snapshot without it may still be on its way.
     */
    private data class Leaving(val open: OpenPhoto, val putBack: Boolean = false)

    /** The view's own move from a photo taken out ([from]) to the one beside it ([to]). */
    private data class Moved(val from: OpenPhoto, val to: OpenPhoto)

    private val placed = MutableStateFlow<Placed?>(null)
    private val loaded = MutableStateFlow<Loaded?>(null)
    private val screenState = MutableStateFlow<PhotoScreen?>(null)
    /** Counted up to have the open photo read again although it is the same one. */
    private val rereads = MutableStateFlow(0)
    /** Whether the next photo read is the first since the view opened: one opened, not stepped to. */
    private var opening = true
    private var copying = false
    private var saving = false

    /** The open photo while it is being taken out, until the snapshot without it has moved the view on. */
    private var leaving: Leaving? = null

    /** The last such move, for an Undo to go back on. */
    private var moved: Moved? = null

    /** The move to go back on as soon as the snapshot has the photo again, unless the user goes elsewhere first. */
    private var goingBack: Moved? = null
    private var prefetched: List<PhotoId>? = null

    /** What the photo view shows, or null while no photo is open. */
    val screen: StateFlow<PhotoScreen?> get() = screenState

    init {
        scope.launch {
            combine(snapshot, nav.photo) { current, open -> current to open }
                .mapLatest { (current, open) -> Triple(open?.let { withContext(cpu) { place(current, it) } }, open, current.version) }
                .collect { (place, open, version) -> onPlaced(place, open, version) }
        }
        scope.launch {
            // A new photo cancels the reads of the one before, so a late result is never shown.
            combine(nav.photo.map { it?.photo }.distinctUntilChanged(), rereads) { id, _ -> id }.mapLatest { id -> if (id == null) null.also { opening = true } else read(id) }.collect { result ->
                loaded.value = result
                publish()
            }
        }
    }

    override fun previous(): StepResult = stepBy(-1)

    override fun next(): StepResult = stepBy(1)

    /**
     * The files of the photos [ids] have changed. If the open one is among them, its picture and details are read again; those on screen stay
     * until the new ones are ready.
     */
    fun filesChanged(ids: Set<PhotoId>) {
        if (nav.photo.value?.photo in ids) rereads.value++
    }

    /** Leaves the photo view for the group it was opened from. */
    fun back() = nav.closePhoto()

    /**
     * Copies the photo on screen. A photo already known to be damaged is not tried: the message says why it can't
     * be copied, unless its file has gone since. Ignored while a copy is running. When its file turns out to have gone, the photo goes, also when she has
     * stepped on meanwhile: then she stays on the photo she is on.
     */
    fun copy() {
        val shown = screenState.value ?: return
        if (copying) return
        val place = nav.photo.value?.copy(photo = shown.photo) ?: return
        copying = true
        scope.launch {
            try {
                // For a damaged one it is only asked whether its file is there.
                val result = if (shown.picture is PictureView.Damaged) CopyResult.NotThere else sharing.copy(shown.photo)
                val message = when (result) {
                    CopyResult.NotThere -> if (gone.hasGone(place, PhotoUse.COPY)) return@launch else ActionMessage.CantCopy(CantCopyReason.DAMAGED)
                    CopyResult.Copied -> ActionMessage.Copied
                    CopyResult.Damaged -> ActionMessage.CantCopy(CantCopyReason.DAMAGED)
                    CopyResult.ClipboardBusy -> ActionMessage.CantCopy(null)
                }
                messages.showAction(message)
            } finally {
                copying = false
            }
        }
    }

    /**
     * Takes the photo on screen out of My photos, without asking. Works whether or not its picture could be shown.
     * Ignored while an earlier one is being saved, while the photo is already out and only waits to leave the screen, for
     * the second press of a double-click (which would take out the next photo too), and in the moment after a step while
     * the photo before is still on screen. A photo opened from an album has no such button, and nothing happens.
     */
    fun notAPhoto() {
        val open = placed.value?.open ?: return
        if (open.from is PhotoSource.Album || !startsLeaving(open)) return
        val nameShown = screenState.value?.takeIf { it.photo == open.photo }?.details?.fileName
        val wasInAlbum = snapshot.value.albums.values.any { open.photo in it.photos }
        save {
            val taken = savedOrReport("take a photo out", reportProblem) {
                // The name first: were it to fail after the mark, there would be no message to undo it from.
                val fileName = nameShown ?: facts.facts(open.photo)?.fileName.orEmpty()
                when (val saved = marks.takeOut(open.photo)) {
                    is SaveResult.Ok -> SaveResult.Ok(ActionMessage.TakenOut(fileName, saved.value, wasInAlbum))
                    SaveResult.DiskFull -> SaveResult.DiskFull
                }
            }
            if (taken == null || taken.mark.images.isEmpty()) leaving = null else messages.showAction(taken)
        }
    }

    /**
     * Takes the photo on screen out of the album it was opened from, without asking. It works and is ignored as [notAPhoto]
     * is. A photo opened from My photos has no such button, and nothing happens.
     */
    fun takeOutOfAlbum() {
        val here = placed.value ?: return
        val album = (here.open.from as? PhotoSource.Album)?.id ?: return
        if (!startsLeaving(here.open)) return
        val place = AlbumPlace(album, here.open.photo)
        save {
            val taken = savedOrReport("take a photo out of an album", reportProblem) { albums.takeOut(place) }
            if (taken == true) messages.showAction(ActionMessage.TakenOutOfAlbum(here.path.last(), place)) else leaving = null
        }
    }

    /** Whether a press that takes out [open] counts now. If so it is leaving from here on. */
    private fun startsLeaving(open: OpenPhoto): Boolean {
        if (open != nav.photo.value || saving || leaving?.putBack == false || !doublePress.accepts()) return false
        leaving = Leaving(open)
        goingBack = null
        return true
    }

    /**
     * **Undo** on [message]: the photo is put back and the message goes. If the view is still where it went when the photo
     * was taken out, it goes back to the photo; otherwise it stays where it is, also after the group's only photo. When it
     * can't be saved the message stays, so it can be tried again. Ignored while a photo is being taken out or put back, and for
     * the second press of a double-click.
     */
    fun undo(message: ActionMessage.TakenOut) {
        if (saving || !doublePress.accepts()) return
        save {
            val putBack = savedOrReport("undo taking a photo out", reportProblem) { marks.undo(message.mark) } ?: return@save
            messages.dismissAction(message)
            if (putBack) wasPutBack { it.from is PhotoSource.Level && it.photo in message.mark.images }
        }
    }

    /**
     * **Undo** on [message]: the photo is put back in that album, and the rest is as for a photo taken out of My photos. One
     * whose file has gone since gets its place back too, but the view then stays where it is, also if the file returns.
     */
    fun undo(message: ActionMessage.TakenOutOfAlbum) {
        if (saving || !doublePress.accepts()) return
        save {
            val putBack = savedOrReport("undo taking a photo out of an album", reportProblem) { albums.undoTakeOut(message.place) } ?: return@save
            messages.dismissAction(message)
            val photo = message.place.photo
            if (putBack && photo in snapshot.value.photos) wasPutBack { it == OpenPhoto(PhotoSource.Album(message.place.album), photo) }
        }
    }

    /** The photo for which [isIt] is true has been put back: the view goes back to it if it is still where that photo's leaving took it. */
    private fun wasPutBack(isIt: (OpenPhoto) -> Boolean) {
        leaving = leaving?.let { if (isIt(it.open)) it.copy(putBack = true) else it }
        goingBack = moved?.takeIf { isIt(it.from) }
        // The snapshot with the photo may have come before the save returned.
        goBack()
    }

    private fun save(change: suspend () -> Unit) {
        saving = true
        scope.launch {
            try {
                change()
            } finally {
                saving = false
            }
        }
    }

    private fun stepBy(offset: Int): StepResult {
        val place = placed.value ?: return StepResult.NOT_READY
        // From the photo last stepped to, whose place may still be being worked out: quick steps must all count.
        val open = nav.photo.value?.takeIf { it.from == place.open.from } ?: return StepResult.NOT_READY
        val index = place.sequence.indexOf(open.photo)
        if (index < 0) return StepResult.NOT_READY
        val beside = place.sequence.getOrNull(index + offset) ?: return if (place.sequence.size == 1) StepResult.ONLY_PHOTO else StepResult.AT_END
        nav.stepTo(beside)
        return StepResult.STEPPED
    }

    private fun place(snapshot: LibrarySnapshot, open: OpenPhoto): Placed? {
        val (sequence, path) = when (val from = open.from) {
            is PhotoSource.Level -> grouping.level(snapshot, from.key)?.let { level -> level.photos to level.path.map { it.name } }
            is PhotoSource.Album -> grouping.albumPhotos(snapshot, from.id)?.let { it to listOf(snapshot.albums.getValue(from.id).name) }
        } ?: return null
        if (open.photo !in sequence) return null
        val folder = snapshot.photos[open.photo]?.folder
        val names = folder?.let { grouping.folderNames(snapshot, it) }.orEmpty()
        return Placed(open, sequence, path.lastOrNull(), path, names)
    }

    /** Shows [open] at its [place] in the snapshot [version], or moves on when it has none there. */
    private fun onPlaced(place: Placed?, open: OpenPhoto?, version: Long) {
        val takenOut = open != null && open == leaving?.open
        // Put back before the snapshot without it came: the one with it follows, so the photo just stays on screen.
        if (takenOut && place == null && leaving?.putBack == true) return
        // Moved on, about to, or put back and still here: nothing is leaving any more.
        if (!takenOut || place == null || leaving?.putBack == true) leaving = null
        if (open != null && place == null) {
            // Taken out by the user: on to the photo beside it. Otherwise the photo, or its group, is no longer there:
            // back to the group (or the nearest level that still exists).
            val beside = if (takenOut) besideOpen() else null
            if (beside != null) nav.stepTo(beside) else nav.photoLeft(version)
            // An older move must not stay behind: the undo of this photo could go back on it.
            if (takenOut) moved = beside?.let { Moved(open, open.copy(photo = it)) }
            return
        }
        // Only the result for the photo open now counts; one for a photo just left is stale.
        placed.value = place?.takeIf { it.open == nav.photo.value }
        goBack()
        place?.let { prefetchAround(it) }
        publish()
    }

    /** Goes back on the move [goingBack] once the photo is in the group again; forgets it when the user has gone elsewhere. */
    private fun goBack() {
        val move = goingBack ?: return
        val here = nav.photo.value == move.to
        if (here && placed.value?.takeIf { it.open == move.to }?.sequence?.contains(move.from.photo) != true) return
        goingBack = null
        if (here) nav.stepTo(move.from.photo)
    }

    /** The photo after the open one as last placed, else the one before it. */
    private fun besideOpen(): PhotoId? {
        val place = placed.value ?: return null
        val index = place.sequence.indexOf(place.open.photo)
        return place.sequence.getOrNull(index + 1) ?: place.sequence.getOrNull(index - 1)
    }

    private fun prefetchAround(place: Placed) {
        val index = place.sequence.indexOf(place.open.photo)
        val neighbours = listOfNotNull(place.sequence.getOrNull(index - 1), place.sequence.getOrNull(index + 1))
        if (neighbours == prefetched) return
        prefetched = neighbours
        pictures.prefetch(neighbours, viewTarget)
    }

    private suspend fun read(id: PhotoId): Loaded {
        val use = if (opening) PhotoUse.OPEN else PhotoUse.SHOW
        opening = false
        // Read again: what is shown stays until all of it can be replaced at once.
        val isShown = loaded.value?.let { it.photo == id && it.picture != PictureView.Loading } == true
        if (!isShown) {
            loaded.value = Loaded(id, PictureView.Loading, null)
            publish()
        }
        val factsRead = facts.facts(id)
        val details = factsRead?.let { PhotoDetailsView(it.takenAt, emptyList(), it.folderPlace, it.camera, it.fileName) }
        if (!isShown) {
            loaded.value = Loaded(id, PictureView.Loading, details)
            publish()
        }
        val picture = when (val result = pictures.load(id, viewTarget)) {
            is ImageResult.Loaded -> PictureView.Shown(converter.toBitmap(result.picture))
            ImageResult.Damaged -> PictureView.Damaged
            ImageResult.NotThere -> {
                val place = nav.photo.value?.takeIf { it.photo == id }
                // Gone: the view is closing, so what it shows until then stays.
                if (place == null || gone.hasGone(place, use)) return loaded.value?.takeIf { it.photo == id } ?: Loaded(id, PictureView.Loading, details)
                PictureView.Damaged
            }
        }
        return Loaded(id, picture, details)
    }

    private fun publish() {
        val place = placed.value
        val open = nav.photo.value
        if (open == null) {
            screenState.value = null
            return
        }
        // Just after a step the place is still being worked out: the previous photo stays on screen for that moment.
        if (place == null || place.open != open) return
        val read = loaded.value?.takeIf { it.photo == open.photo }
        screenState.value = PhotoScreen(
            photo = open.photo,
            groupName = place.groupName,
            path = place.path,
            position = place.sequence.indexOf(open.photo) + 1,
            count = place.sequence.size,
            picture = read?.picture ?: PictureView.Loading,
            details = read?.details?.copy(folderNames = place.folderNames),
            inAlbum = open.from is PhotoSource.Album,
        )
    }
}
