package photopher.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.album.PhotosPut
import photopher.services.album.AlbumChanges
import photopher.core.photo.Verdict
import photopher.core.ports.ChoiceMade
import photopher.services.gone.GoneFiles
import photopher.services.gone.GoneResult
import photopher.services.review.ImageMarks
import photopher.services.review.Mark
import photopher.core.place.FolderId
import photopher.core.library.FolderNode
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.LocationKey
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.DriveDetails
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.SaveResult
import photopher.core.ports.SettingsFile
import photopher.core.ports.SettingsLoad
import photopher.core.ports.StoredPreview
import photopher.core.ports.ThumbnailStore
import photopher.core.ports.FolderPicker
import photopher.core.settings.Settings
import photopher.core.tracking.AddCheck
import photopher.core.tracking.PickedFolder
import photopher.core.tracking.Suggestion
import photopher.core.place.TrackedFolderId
import photopher.services.tracking.FolderAdding
import photopher.services.tracking.FolderTracking
import photopher.services.welcome.WelcomeActions
import photopher.ui.browse.PreviewDecoder
import java.nio.file.Path
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

/**
 * A dispatcher that hands every block to [delegate] and remembers that it did, so a test can tell
 * which work ran "on" this dispatcher.
 */
class RecordingDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
    private val depth = AtomicInteger(0)
    private val dispatches = AtomicInteger(0)

    /** How many blocks were handed to this dispatcher. */
    val dispatchCount: Int get() = dispatches.get()

    /** True while a block dispatched through this dispatcher is running on the calling thread's turn. */
    val isRunningOnIt: Boolean get() = depth.get() > 0

    override fun isDispatchNeeded(context: CoroutineContext): Boolean = delegate.isDispatchNeeded(context)

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        dispatches.incrementAndGet()
        delegate.dispatch(context, Runnable {
            depth.incrementAndGet()
            try {
                block.run()
            } finally {
                depth.decrementAndGet()
            }
        })
    }
}

val testDrive = DriveDetails(DriveIdentity("ABCD1234"), "Windows")

fun suggestion(name: String, kind: KnownFolderKind = KnownFolderKind.PICTURES, path: String = "C:/Users/test/$name"): Suggestion =
    Suggestion(kind, Path.of(path), name, testDrive)

/** A tracking fake that gives a fixed list of suggestions and counts the asks. */
class FakeFolderTracking(var suggestionList: List<Suggestion> = emptyList()) : FolderTracking {
    var suggestionCalls = 0
        private set

    /** Replaceable so a test can make the lookup throw or suspend. */
    var suggestionsAnswer: suspend () -> List<Suggestion> = { suggestionList }

    override suspend fun suggestions(): List<Suggestion> {
        suggestionCalls++
        return suggestionsAnswer()
    }

    override suspend fun addSuggested(chosen: List<Suggestion>, completingWelcome: Boolean): SaveResult<List<TrackedFolderId>> =
        error("The Welcome state never tracks folders itself; it asks WelcomeActions.")
}

/** A WelcomeActions fake. Each answer can be replaced, and can suspend. */
class FakeWelcomeActions : WelcomeActions {
    val completeCalls = mutableListOf<List<Suggestion>>()
    var skipCalls = 0
        private set
    var completeAnswer: suspend (List<Suggestion>) -> SaveResult<Unit> = { SaveResult.Ok(Unit) }
    var skipAnswer: suspend () -> SaveResult<Unit> = { SaveResult.Ok(Unit) }

    override suspend fun complete(chosen: List<Suggestion>): SaveResult<Unit> {
        completeCalls += chosen
        return completeAnswer(chosen)
    }

    override suspend fun skip(): SaveResult<Unit> {
        skipCalls++
        return skipAnswer()
    }
}

/** An in-memory preview store. Records reads and lets a test hook into each read. */
class FakeThumbnailStore(private val readDispatcher: RecordingDispatcher? = null) : ThumbnailStore {
    val previews = ConcurrentHashMap<PhotoId, StoredPreview>()
    private val storedFlow = MutableSharedFlow<Set<PhotoId>>(extraBufferCapacity = 64)
    override val stored: SharedFlow<Set<PhotoId>> = storedFlow

    /** Number of subscribers to [stored] right now. */
    val storedSubscribers: Int get() = storedFlow.subscriptionCount.value

    var getCalls = 0
        private set
    val readsRanOnIo = mutableListOf<Boolean>()
    var getWasCancelled = false
        private set

    /** When set, [get] waits for it before answering. */
    var getGate: CompletableDeferred<Unit>? = null

    /** Runs inside [get] after the lookup and before it answers (to make a race). Gets the call number from 1. */
    var duringGet: suspend (id: PhotoId, callNumber: Int) -> Unit = { _, _ -> }

    suspend fun emitStored(ids: Set<PhotoId>) = storedFlow.emit(ids)

    fun add(id: PhotoId, jpegMarker: Byte = id.value.toByte()): StoredPreview =
        storedPreview(id, jpegMarker).also { previews[id] = it }

    override suspend fun get(id: PhotoId): StoredPreview? {
        getCalls++
        val callNumber = getCalls
        readsRanOnIo += readDispatcher?.isRunningOnIt ?: false
        val found = previews[id]
        try {
            getGate?.await()
            duringGet(id, callNumber)
        } catch (e: kotlinx.coroutines.CancellationException) {
            getWasCancelled = true
            throw e
        }
        return found
    }

    override suspend fun put(preview: StoredPreview): SaveResult<Unit> {
        previews[preview.photoId] = preview
        return SaveResult.Ok(Unit)
    }

    override suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit> {
        previews.forEach { this.previews[it.photoId] = it }
        return SaveResult.Ok(Unit)
    }

    override suspend fun remove(ids: Collection<PhotoId>): SaveResult<Unit> {
        ids.forEach(previews::remove)
        return SaveResult.Ok(Unit)
    }

    override suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint> =
        ids.mapNotNull { id -> previews[id]?.let { id to it.fingerprint } }.toMap()
}

fun storedPreview(id: PhotoId, marker: Byte = id.value.toByte()): StoredPreview =
    StoredPreview(id, LocationKey("key-${id.value}"), Fingerprint(1, 1), byteArrayOf(marker))

/**
 * A blank square image made through Skia directly. `ImageBitmap(width, height)` needs the Compose window runtime
 * to have registered its graphics, which a plain unit test never starts; the Skia route is the one the real
 * decoder takes.
 */
fun previewBitmap(edge: Int = FakePreviewDecoder.PREVIEW_EDGE): ImageBitmap =
    Image.makeRaster(ImageInfo.makeN32Premul(edge, edge), ByteArray(edge * edge * 4), edge * 4).toComposeImageBitmap()

/** A decoder fake: counts decodes and answers with [answer]. */
class FakePreviewDecoder(
    var answer: (ByteArray) -> ImageBitmap? = { previewBitmap() },
) : PreviewDecoder {
    var decodeCalls = 0
        private set

    override suspend fun decode(jpeg: ByteArray): ImageBitmap? {
        decodeCalls++
        return answer(jpeg)
    }

    companion object {
        const val PREVIEW_EDGE = 240
        /** What one decoded 240 x 240 preview weighs: four bytes a pixel. */
        const val PREVIEW_BYTES = PREVIEW_EDGE * PREVIEW_EDGE * 4L
    }
}

// Snapshot builders. All folders sit on one drive unless a test says otherwise.

val snapshotDrive = DriveIdentity("D1")

fun trackedFolder(
    id: Long, path: String, name: String, reachedByOuter: Boolean = false, drive: DriveIdentity = snapshotDrive,
) = TrackedFolder(TrackedFolderId(id), drive, path, UpperCaseUtf16PathKeys.keyOf(path), name, reachedByOuter)

fun folderNode(id: Long, path: String, parent: Long? = null, drive: DriveIdentity = snapshotDrive) =
    FolderNode(FolderId(id), drive, path, UpperCaseUtf16PathKeys.keyOf(path), parent?.let { FolderId(it) })

fun photoSummary(id: Long, folder: Long, fileName: String, takenAt: LocalDateTime? = null, camera: Camera = Camera.NOT_RECORDED) =
    PhotoSummary(PhotoId(id), FolderId(folder), fileName, UpperCaseUtf16PathKeys.keyOf(fileName), takenAt, camera)

fun snapshotOf(
    version: Long,
    tracked: List<TrackedFolder> = emptyList(),
    folders: List<FolderNode> = emptyList(),
    photos: List<PhotoSummary> = emptyList(),
    albums: List<Album> = emptyList(),
) = LibrarySnapshot(version, photos.associateBy { it.id }, folders.associateBy { it.id }, tracked, albums = albums.associateBy { it.id })

/** An album holding the photos with these ids. */
fun album(id: Long, name: String, vararg photos: Long) = Album(AlbumId(id), name, photos.map(::PhotoId).toSet())


/** A folder picker that gives the next answer from [answers] (null: the user cancelled) and counts the opens. */
class FakeFolderPicker(vararg answers: Path?) : FolderPicker {
    private val queue = ArrayDeque(answers.toList())
    var opens = 0
        private set

    /** Replaceable so a test can make the picker throw or wait. */
    var answer: suspend () -> Path? = { queue.removeFirstOrNull() }

    override suspend fun pickFolder(): Path? {
        opens++
        return answer()
    }
}

/** A picked folder at [path], filled in with its own name, among [namesInUse]. */
fun pickedFolder(path: String, namesInUse: List<String> = emptyList(), filledName: String = Path.of(path).fileName.toString()): PickedFolder =
    PickedFolder(Path.of(path), UpperCaseUtf16PathKeys.keyOf(path), testDrive, filledName, namesInUse)

/** An adding fake: [checks] answers each picked path; [add] records what was added and answers [addAnswer]. */
class FakeFolderAdding : FolderAdding {
    val checks = mutableMapOf<Path, AddCheck>()
    val checked = mutableListOf<Path>()
    val added = mutableListOf<Pair<PickedFolder, String>>()
    var checkAnswer: suspend (Path) -> AddCheck = { path -> checks[path] ?: AddCheck.CanAdd(pickedFolder(path.toString())) }
    var addAnswer: suspend (PickedFolder, String) -> SaveResult<TrackedFolderId> = { _, _ -> SaveResult.Ok(TrackedFolderId(99)) }

    override suspend fun checkAdd(path: Path): AddCheck {
        checked.add(path)
        return checkAnswer(path)
    }

    override suspend fun add(picked: PickedFolder, name: String): SaveResult<TrackedFolderId> {
        added += picked to name
        return addAnswer(picked, name)
    }
}

/** Says what became of each photo that is asked about: [answer], which can also suspend or throw. */
class FakeGoneFiles : GoneFiles {
    val asked = mutableListOf<PhotoId>()
    var answer: suspend (PhotoId) -> SaveResult<GoneResult> = { SaveResult.Ok(GoneResult.MarkedMissing("IMG_${it.value}.JPG")) }

    override suspend fun markGone(id: PhotoId): SaveResult<GoneResult> {
        asked += id
        return answer(id)
    }
}

/** A settings file in memory holding [content]. [answer] is what each save gives, and can suspend or throw. */
class FakeSettingsFile(var content: Settings = Settings()) : SettingsFile {
    val saved = mutableListOf<Settings>()
    var answer: suspend () -> SaveResult<Unit> = { SaveResult.Ok(Unit) }

    override suspend fun load(): SettingsLoad = SettingsLoad.Ok(content)

    override suspend fun save(settings: Settings): SaveResult<Unit> = answer().also {
        if (it is SaveResult.Ok) {
            content = settings
            saved += settings
        }
    }
}

/**
 * Marks that are saved in memory: [saved] is every image's present choice, [calls] what was asked. [answer] runs before
 * each call and can suspend, throw, or give DiskFull instead of saving. [onSaved] runs after each one that was saved.
 */
class FakeMarks : ImageMarks {
    val saved = mutableMapOf<PhotoId, Verdict?>()
    val calls = mutableListOf<String>()
    var answer: suspend () -> SaveResult<Unit> = { SaveResult.Ok(Unit) }
    var onSaved: suspend () -> Unit = {}

    /** Images that can't be marked, as they are no longer what the mark is for. */
    val unchangeable = mutableSetOf<PhotoId>()

    override suspend fun markPhoto(id: PhotoId) = mark("photo", listOf(id), Verdict.PHOTO)
    override suspend fun markNotPhotos(ids: List<PhotoId>) = mark("not photos", ids, Verdict.NOT_PHOTO)
    override suspend fun takeOut(id: PhotoId) = mark("take out", listOf(id), Verdict.LEFT_OUT)

    override suspend fun undo(mark: Mark): SaveResult<Boolean> {
        calls += "undo ${mark.images.map { it.value }}"
        if (answer() == SaveResult.DiskFull) return SaveResult.DiskFull
        val undone = mark.choices.filter { it.id !in unchangeable }
        undone.forEach { saved[it.id] = it.before }
        onSaved()
        return SaveResult.Ok(undone.isNotEmpty())
    }

    private suspend fun mark(what: String, ids: List<PhotoId>, choice: Verdict): SaveResult<Mark> {
        calls += "$what ${ids.map { it.value }}"
        if (answer() == SaveResult.DiskFull) return SaveResult.DiskFull
        val choices = (ids - unchangeable).map { ChoiceMade(it, saved[it], choice) }
        choices.forEach { saved[it.id] = choice }
        onSaved()
        return SaveResult.Ok(Mark(choices))
    }
}

/**
 * Album changes that record what was asked in [calls]. [answer] runs before each call and can suspend, throw, or give
 * DiskFull instead of saving. Everything but making an album says it changed something only while [changesAnything].
 * [takenOut] is what is out of its album now, and [onSaved] runs after each call that was saved.
 */
class FakeAlbums : AlbumChanges {
    val calls = mutableListOf<String>()
    var answer: suspend () -> SaveResult<Unit> = { SaveResult.Ok(Unit) }
    var changesAnything = true
    val takenOut = mutableSetOf<AlbumPlace>()
    var onSaved: suspend () -> Unit = {}

    /** Of the photos added, those that are in the album already. */
    var alreadyIn = emptySet<PhotoId>()

    override suspend fun make(name: String, photos: Set<PhotoId>): SaveResult<Album> =
        save("make $name with ${photos.map { it.value }}", Album(AlbumId(77), name, photos.filterTo(LinkedHashSet()) { changesAnything }))

    override suspend fun add(album: AlbumId, photos: Set<PhotoId>): SaveResult<PhotosPut> =
        save("add ${photos.map { it.value }} to ${album.value}", PhotosPut(if (changesAnything) photos - alreadyIn else emptySet(), alreadyIn))

    override suspend fun undoAdd(album: AlbumId, photos: Set<PhotoId>): SaveResult<Boolean> =
        save("undo ${photos.map { it.value }} in ${album.value}", changesAnything)

    override suspend fun takeOut(place: AlbumPlace): SaveResult<Boolean> =
        save("take ${place.photo.value} from ${place.album.value}", changesAnything) { takenOut += place }

    override suspend fun undoTakeOut(place: AlbumPlace): SaveResult<Boolean> =
        save("put back ${place.photo.value} in ${place.album.value}", changesAnything) { takenOut -= place }

    override suspend fun rename(id: AlbumId, name: String): SaveResult<Boolean> = save("rename ${id.value} to $name", changesAnything)

    override suspend fun delete(id: AlbumId): SaveResult<Boolean> = save("delete ${id.value}", changesAnything)

    private suspend fun <T> save(call: String, value: T, change: () -> Unit = {}): SaveResult<T> {
        calls += call
        if (answer() == SaveResult.DiskFull) return SaveResult.DiskFull
        if (changesAnything) change()
        onSaved()
        return SaveResult.Ok(value)
    }
}
