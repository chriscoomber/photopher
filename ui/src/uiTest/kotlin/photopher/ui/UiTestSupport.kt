package photopher.ui

import photopher.core.scan.ScanResult
import photopher.core.ports.LockJobs
import photopher.core.work.LibraryChange
import photopher.core.work.LockJob
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.album.AlbumPlace
import photopher.core.album.PhotosPut
import photopher.core.appearance.Appearance
import photopher.core.concurrency.AppDispatchers
import photopher.core.grouping.ShowBy
import photopher.core.library.FolderNode
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.LocationKey
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.ChoiceMade
import photopher.core.ports.Clock
import photopher.core.ports.DriveDetails
import photopher.core.ports.FolderPicker
import photopher.core.ports.KnownFolderKind
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.SettingsFile
import photopher.core.ports.SettingsLoad
import photopher.core.ports.StoredPreview
import photopher.core.ports.TargetSize
import photopher.core.ports.ThumbnailStore
import photopher.core.settings.Settings
import photopher.core.tracking.AddCheck
import photopher.core.tracking.NameRules
import photopher.core.tracking.PickedFolder
import photopher.core.tracking.Suggestion
import photopher.core.work.LockKind
import photopher.core.work.LockOutcome
import photopher.core.tracking.StopImpact
import photopher.core.tracking.StopPlan
import photopher.core.work.LockState
import photopher.services.album.AlbumChanges
import photopher.services.gone.GoneFiles
import photopher.services.gone.GoneResult
import photopher.services.photo.CopyResult
import photopher.services.photo.ImageResult
import photopher.services.photo.PhotoFacts
import photopher.services.photo.PhotoFactsSource
import photopher.services.photo.PhotoPictures
import photopher.services.photo.PhotoSharing
import photopher.services.review.ImageMarks
import photopher.services.review.LeftOutFolder
import photopher.services.review.LeftOutItem
import photopher.services.review.LeftOutReview
import photopher.services.review.Mark
import photopher.services.settings.Prefs
import photopher.services.tracking.FolderAdding
import photopher.services.tracking.FolderNaming
import photopher.services.tracking.FolderStopping
import photopher.services.tracking.FolderTracking
import photopher.services.welcome.WelcomeActions
import photopher.ui.app.UiParts
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

/** The four combinations of the appearance choices that the layout must fit in (fewer animations changes no size). */
val appearanceCombinations: List<Pair<String, Appearance>> = listOf(
    "normal" to Appearance.DEFAULT,
    "larger text" to Appearance.DEFAULT.copy(largerText = true),
    "high contrast" to Appearance.DEFAULT.copy(highContrast = true),
    "larger text and high contrast" to Appearance.DEFAULT.copy(largerText = true, highContrast = true),
)

val testDrive = DriveDetails(DriveIdentity("ABCD1234"), "Windows")

fun suggestionOf(name: String, kind: KnownFolderKind = KnownFolderKind.PICTURES, path: String = "C:\\Users\\test\\$name"): Suggestion =
    Suggestion(kind, Path.of(path), name, testDrive)

/** A tracking fake that gives a fixed list of suggestions, after [gate] opens when one is set. */
class FakeTracking(var suggestionList: List<Suggestion> = emptyList(), var gate: CompletableDeferred<Unit>? = null) : FolderTracking {
    override suspend fun suggestions(): List<Suggestion> {
        gate?.await()
        return suggestionList
    }

    override suspend fun addSuggested(chosen: List<Suggestion>, completingWelcome: Boolean): SaveResult<List<TrackedFolderId>> =
        error("the screens never track folders themselves; they ask the welcome actions")
}

/** A welcome-actions fake that records what it was asked and answers with [onComplete] and [onSkip]. */
class FakeWelcome : WelcomeActions {
    val completed = mutableListOf<List<Suggestion>>()
    var skipped = 0
    var onComplete: suspend (List<Suggestion>) -> SaveResult<Unit> = { SaveResult.Ok(Unit) }
    var onSkip: suspend () -> SaveResult<Unit> = { SaveResult.Ok(Unit) }

    override suspend fun complete(chosen: List<Suggestion>): SaveResult<Unit> {
        completed += chosen
        return onComplete(chosen)
    }

    override suspend fun skip(): SaveResult<Unit> {
        skipped++
        return onSkip()
    }
}

/** An in-memory preview store. */
class FakeStore : ThumbnailStore {
    val previews = ConcurrentHashMap<PhotoId, StoredPreview>()
    private val storedFlow = MutableSharedFlow<Set<PhotoId>>(extraBufferCapacity = 64)
    override val stored: SharedFlow<Set<PhotoId>> = storedFlow

    fun add(id: PhotoId) {
        previews[id] = StoredPreview(id, LocationKey("key-${id.value}"), Fingerprint(1, 1), byteArrayOf(id.value.toByte()))
    }

    suspend fun announce(ids: Set<PhotoId>) = storedFlow.emit(ids)

    override suspend fun put(preview: StoredPreview): SaveResult<Unit> = SaveResult.Ok(Unit).also { previews[preview.photoId] = preview }

    override suspend fun get(id: PhotoId): StoredPreview? = previews[id]

    override suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit> =
        SaveResult.Ok(Unit).also { previews.forEach { this.previews[it.photoId] = it } }

    override suspend fun remove(ids: Collection<PhotoId>): SaveResult<Unit> = SaveResult.Ok(Unit).also { ids.forEach(previews::remove) }

    override suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint> =
        ids.mapNotNull { id -> previews[id]?.let { id to it.fingerprint } }.toMap()
}

/** Every preview decodes to a blank square. Built through Skia, because an `ImageBitmap(w, h)` needs a running window. */
fun blankPreview(edge: Int = 240) =
    Image.makeRaster(ImageInfo.makeN32Premul(edge, edge), ByteArray(edge * edge * 4), edge * 4).toComposeImageBitmap()

private val io: CoroutineDispatcher = Dispatchers.IO

/** The contexts the screens use; all of them real, because the fakes do no blocking work. */
fun testDispatchers() = AppDispatchers(io, Dispatchers.Default, io, io, io)

/**
 * Pictures for the photo view: each photo is a [width] x [height] picture in its own grey, except those in
 * [damaged] and those with no file in [notThere]; a photo with a [gates] entry waits for it.
 */
class FakePictures(var width: Int = 600, var height: Int = 400) : PhotoPictures {
    val damaged: MutableSet<PhotoId> = ConcurrentHashMap.newKeySet()
    val notThere: MutableSet<PhotoId> = ConcurrentHashMap.newKeySet()
    val gates = ConcurrentHashMap<PhotoId, CompletableDeferred<Unit>>()

    override suspend fun load(id: PhotoId, target: TargetSize): ImageResult {
        gates[id]?.await()
        if (id in notThere) return ImageResult.NotThere
        if (id in damaged) return ImageResult.Damaged
        val grey = (id.value * 40 % 200 + 30).toByte()
        val rgba = ByteArray(width * height * 4) { if (it % 4 == 3) -1 else grey }
        return ImageResult.Loaded(RgbaPicture(width, height, rgba))
    }

    override fun prefetch(ids: List<PhotoId>, target: TargetSize) = Unit
}

/** Facts for every photo in [snapshot]: taken on Christmas Day 2019 unless the snapshot says otherwise, by a Canon. */
class FakeFacts(private val fileNames: Map<Long, String> = emptyMap(), private val snapshot: () -> LibrarySnapshot) : PhotoFactsSource {
    /** The photo's file name: its own in [fileNames], or one made from its number. */
    fun nameOf(id: PhotoId): String = fileNames[id.value] ?: "IMG_${id.value}.JPG"

    override suspend fun facts(id: PhotoId): PhotoFacts? {
        val current = snapshot()
        val photo = current.photos[id] ?: return null
        val folder = current.folders[photo.folder] ?: return null
        return PhotoFacts(photo.takenAt, Camera("Canon", "Canon EOS 450D"), nameOf(id), folder.path)
    }
}

/** A sharing fake that records what was copied and answers with [answer], once [gate] is open. */
class FakeSharing(var answer: CopyResult = CopyResult.Copied) : PhotoSharing {
    val copied: MutableList<PhotoId> = java.util.Collections.synchronizedList(mutableListOf())
    @Volatile var gate: CompletableDeferred<Unit>? = null

    override suspend fun copy(id: PhotoId): CopyResult {
        copied += id
        gate?.await()
        return answer
    }
}

/** A folder picker that gives [next] each time (null: the user cancelled), once [gate] is open, and counts the opens. */
class FakePicker(@Volatile var next: Path? = null, private val gate: CompletableDeferred<Unit>? = null) : FolderPicker {
    @Volatile var opens = 0
        private set

    override suspend fun pickFolder(): Path? {
        opens++
        gate?.await()
        return next
    }
}

/** A picked folder at [path] on the test drive, filled in with its own name (cut to 40 letters), among [namesInUse]. */
fun pickedFolder(path: String, namesInUse: List<String> = emptyList()): PickedFolder =
    PickedFolder(Path.of(path), UpperCaseUtf16PathKeys.keyOf(path), DriveDetails(snapshotDrive, "Windows"), NameRules.fit(Path.of(path).fileName.toString()), namesInUse)

/**
 * An adding fake: each picked path is answered from [checks], else can be added among [namesInUse]; [added] records
 * what was added. Adding answers [addAnswer].
 */
class FakeAdding(@Volatile var namesInUse: List<String> = emptyList()) : FolderAdding {
    val checks = ConcurrentHashMap<Path, AddCheck>()
    val added: MutableList<Pair<PickedFolder, String>> = java.util.Collections.synchronizedList(mutableListOf())
    @Volatile var addAnswer: SaveResult<TrackedFolderId> = SaveResult.Ok(TrackedFolderId(99))

    override suspend fun checkAdd(path: Path): AddCheck = checks[path] ?: AddCheck.CanAdd(pickedFolder(path.toString(), namesInUse))

    override suspend fun add(picked: PickedFolder, name: String): SaveResult<TrackedFolderId> {
        added += picked to name
        return addAnswer
    }
}

/** Changes a tracked folder's name in [snapshot], as the real library would; while [full], nothing is saved. */
class FakeNaming(private val snapshot: MutableStateFlow<LibrarySnapshot>) : FolderNaming {
    /** Every call, saved or not: the folder and the name given. */
    val calls: MutableList<Pair<Long, String>> = java.util.Collections.synchronizedList(mutableListOf())
    @Volatile var full = false

    override suspend fun rename(id: TrackedFolderId, name: String): SaveResult<Boolean> {
        calls += id.value to name
        if (full) return SaveResult.DiskFull
        snapshot.update { library ->
            library.copy(version = library.version + 1, trackedFolders = library.trackedFolders.map { if (it.id == id) it.copy(name = name) else it })
        }
        return SaveResult.Ok(true)
    }
}

/**
 * Stops using folders in [snapshot] by the real plan, as the real library would: their photos leave the albums in [places] and
 * their left-out images leave [review]. While [full], nothing is saved.
 */
class FakeStopping(private val snapshot: MutableStateFlow<LibrarySnapshot>, private val review: FakeReview, private val places: FakeAlbumPlaces) : FolderStopping {
    /** Every folder that was to be stopped, done or not. */
    val calls: MutableList<Long> = java.util.Collections.synchronizedList(mutableListOf())
    @Volatile var full = false

    /** Whether she has said of some image in any folder what it is. */
    @Volatile var choicesMade = false

    /** Held until this opens, when set, before the impact is known. */
    @Volatile var gate: CompletableDeferred<Unit>? = null

    /** Held until this opens, when set, before a folder is stopped. */
    @Volatile var stopGate: CompletableDeferred<Unit>? = null

    override suspend fun stopImpact(library: LibrarySnapshot, id: TrackedFolderId): StopImpact? {
        gate?.await()
        return StopPlan.of(id, library.trackedFolders)?.let { StopImpact.of(it, library, choicesMade && it.stillInside == null) }
    }

    override suspend fun stop(id: TrackedFolderId): SaveResult<Boolean> {
        calls += id.value
        stopGate?.await()
        if (full) return SaveResult.DiskFull
        val library = snapshot.value
        val plan = StopPlan.of(id, library.trackedFolders) ?: return SaveResult.Ok(false)
        val going = library.folders.values.filter { plan.forgets(it.pathKey) }.map { it.id }.toSet()
        val photos = library.photos.values.filter { it.folder in going }.map { it.id }.toSet()
        library.albums.keys.forEach { album -> places.change(album) { it - photos } }
        val leftOut = review.folders.filter { it.id in going }.sumOf { it.images.size }
        review.folders = review.folders.filter { it.id !in going }
        snapshot.update { old ->
            places.shownIn(
                old.copy(
                    version = old.version + 1, photos = old.photos - photos, folders = old.folders - going, leftOutCount = old.leftOutCount - leftOut,
                    trackedFolders = old.trackedFolders.filter { it.id != id }.map { it.copy(reachedByOuter = plan.flagChanges[it.id] ?: it.reachedByOuter) },
                ),
            )
        }
        return SaveResult.Ok(true)
    }
}

/** A settings file in memory that starts with [showBy] and [explainFullWindow]; while [full], no save works. */
class FakeSettings(showBy: ShowBy, explainFullWindow: Boolean = true) : SettingsFile {
    @Volatile var content = Settings(showBy, explainFullWindow)
        private set
    @Volatile var full = false

    override suspend fun load(): SettingsLoad = SettingsLoad.Ok(content)

    override suspend fun save(settings: Settings): SaveResult<Unit> {
        if (full) return SaveResult.DiskFull
        content = settings
        return SaveResult.Ok(Unit)
    }
}

/**
 * Left-out images for the review screen: [folders] is the list, and each image's picture is what [pictures] gives for its
 * id. [shown] records the images opened.
 */
class FakeReview(@Volatile var folders: List<LeftOutFolder>, private val pictures: FakePictures) : LeftOutReview {
    val shown: MutableList<PhotoId> = java.util.Collections.synchronizedList(mutableListOf())

    /** Whether an image still waits to be checked; one that doesn't is listed only when asked to be kept. */
    var waits: (PhotoId) -> Boolean = { true }

    override suspend fun leftOut(keep: Set<PhotoId>): List<LeftOutFolder> = folders
        .map { folder -> folder.copy(images = folder.images.filter { waits(it.id) || it.id in keep }) }
        .filter { it.images.isNotEmpty() }

    override suspend fun show(id: PhotoId, target: TargetSize): ImageResult {
        shown += id
        return pictures.load(id, target)
    }
}

/**
 * Marks kept in memory, with [snapshot] and [review]'s list following them as the real library does. A photo taken out
 * is listed under the heading of its folder's path, and leaves the albums in [places] until it is a photo again. While
 * [full], nothing can be saved.
 */
class FakeMarks(private val snapshot: MutableStateFlow<LibrarySnapshot>, private val review: FakeReview, private val places: FakeAlbumPlaces, private val nameOf: (PhotoId) -> String) : ImageMarks {
    val choices = ConcurrentHashMap<PhotoId, Verdict>()
    @Volatile var full = false
    private val photosAtFirst = snapshot.value.photos
    private val listedAtFirst = review.folders.flatMap { folder -> folder.images.map { it.id } }.toSet()

    init { review.waits = { verdictOf(it) == Verdict.LEFT_OUT } }

    override suspend fun markPhoto(id: PhotoId) = mark(listOf(id), Verdict.LEFT_OUT, Verdict.PHOTO)
    override suspend fun markNotPhotos(ids: List<PhotoId>) = mark(ids, Verdict.LEFT_OUT, Verdict.NOT_PHOTO)
    override suspend fun takeOut(id: PhotoId) = mark(listOf(id), Verdict.PHOTO, Verdict.LEFT_OUT)

    override suspend fun undo(mark: Mark): SaveResult<Boolean> {
        if (full) return SaveResult.DiskFull
        val undone = mark.choices.filter { choices[it.id] == it.now }
        undone.forEach { change(it.id, it.before) }
        return SaveResult.Ok(undone.isNotEmpty())
    }

    private fun mark(ids: List<PhotoId>, from: Verdict, choice: Verdict): SaveResult<Mark> {
        if (full) return SaveResult.DiskFull
        return SaveResult.Ok(Mark(ids.filter { verdictOf(it) == from }.map { id -> ChoiceMade(id, choices[id], choice).also { change(id, choice) } }))
    }

    private fun verdictOf(id: PhotoId): Verdict = choices[id] ?: if (id in listedAtFirst) Verdict.LEFT_OUT else Verdict.PHOTO

    private fun change(id: PhotoId, choice: Verdict?) {
        val before = verdictOf(id)
        if (choice == null) choices.remove(id) else choices[id] = choice
        val now = verdictOf(id)
        if (now == Verdict.LEFT_OUT && review.folders.none { folder -> folder.images.any { it.id == id } }) list(id)
        snapshot.update { old ->
            places.shownIn(old.copy(
                version = old.version + 1,
                photos = if (now == Verdict.PHOTO) old.photos + (id to photoOf(id)) else old.photos - id,
                leftOutCount = old.leftOutCount - (if (before == Verdict.LEFT_OUT) 1 else 0) + (if (now == Verdict.LEFT_OUT) 1 else 0),
            ))
        }
    }

    private fun photoOf(id: PhotoId): PhotoSummary = photosAtFirst[id]
        ?: review.folders.first { folder -> folder.images.any { it.id == id } }.let { folder ->
            photoSummary(id.value, folder.id.value, folder.images.first { it.id == id }.fileName)
        }

    private fun list(id: PhotoId) {
        val folder = photosAtFirst.getValue(id).folder
        val item = LeftOutItem(id, nameOf(id))
        val known = review.folders.find { it.id == folder }
        review.folders = if (known != null) {
            review.folders.map { if (it.id == folder) it.copy(images = it.images + item) else it }
        } else {
            val place = snapshot.value.folders.getValue(folder).path
            review.folders + LeftOutFolder(folder, place.substringAfterLast('\\'), place, listOf(item))
        }
    }
}

/**
 * Takes a photo or image that is asked about out of [snapshot], or of [review]'s list, as the real library does when its file has gone. It
 * leaves its albums in [places] with it. One that [pictures] has as damaged is there and stays, and while [folderUnreachable], every one does.
 */
class FakeGone(
    private val snapshot: MutableStateFlow<LibrarySnapshot>, private val review: FakeReview, private val places: FakeAlbumPlaces, private val pictures: FakePictures,
) : GoneFiles {
    val asked: MutableList<PhotoId> = java.util.Collections.synchronizedList(mutableListOf())
    @Volatile var folderUnreachable = false

    override suspend fun markGone(id: PhotoId): SaveResult<GoneResult> {
        asked += id
        if (folderUnreachable) return SaveResult.Ok(GoneResult.FolderUnreachable)
        if (id in pictures.damaged) return SaveResult.Ok(GoneResult.StillThere)
        val image = review.folders.flatMap { it.images }.find { it.id == id }
        val fileName = image?.fileName ?: snapshot.value.photos[id]?.fileName ?: return SaveResult.Ok(GoneResult.AlreadyGone)
        if (image != null) review.folders = review.folders.map { folder -> folder.copy(images = folder.images - image) }.filter { it.images.isNotEmpty() }
        snapshot.update { old ->
            places.shownIn(old.copy(version = old.version + 1, photos = old.photos - id, leftOutCount = old.leftOutCount - if (image != null) 1 else 0))
        }
        return SaveResult.Ok(GoneResult.MarkedMissing(fileName))
    }
}

/** Every photo put in each album, shown now or not, as the catalog keeps them. */
class FakeAlbumPlaces(albums: Collection<Album>) {
    private val all = ConcurrentHashMap(albums.associateBy { it.id })

    fun put(album: Album) { all[album.id] = album }

    fun change(id: AlbumId, change: (Set<PhotoId>) -> Set<PhotoId>) { all.computeIfPresent(id) { _, album -> album.copy(photos = change(album.photos)) } }

    fun rename(id: AlbumId, name: String) { all.computeIfPresent(id) { _, album -> album.copy(name = name) } }

    fun delete(id: AlbumId) { all.remove(id) }

    /** [library] with every album, each with those of its photos that are in the library. */
    fun shownIn(library: LibrarySnapshot): LibrarySnapshot =
        library.copy(albums = all.mapValues { (_, album) -> album.copy(photos = album.photos.filterTo(HashSet()) { it in library.photos }) })
}

/**
 * Album changes kept in [places], with [snapshot] following them as the real library does. [calls] is what was asked; while
 * [full], nothing can be saved. New albums get ids from 1000.
 */
class FakeAlbums(private val snapshot: MutableStateFlow<LibrarySnapshot>, private val places: FakeAlbumPlaces) : AlbumChanges {
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    @Volatile var full = false
    private var nextId = 1000L

    override suspend fun make(name: String, photos: Set<PhotoId>): SaveResult<Album> {
        val album = Album(AlbumId(nextId++), name, photos)
        return save("make $name with ${photos.map { it.value }}", album) { places.put(album) }
    }

    override suspend fun add(album: AlbumId, photos: Set<PhotoId>): SaveResult<PhotosPut> {
        val alreadyIn = photos intersect snapshot.value.albums.getValue(album).photos
        return save("add ${photos.map { it.value }} to ${album.value}", PhotosPut(photos - alreadyIn, alreadyIn)) { places.change(album) { it + photos } }
    }

    override suspend fun undoAdd(album: AlbumId, photos: Set<PhotoId>): SaveResult<Boolean> =
        save("undo ${photos.map { it.value }} in ${album.value}", true) { places.change(album) { it - photos } }

    override suspend fun takeOut(place: AlbumPlace): SaveResult<Boolean> =
        save("take ${place.photo.value} from ${place.album.value}", true) { places.change(place.album) { it - place.photo } }

    override suspend fun undoTakeOut(place: AlbumPlace): SaveResult<Boolean> =
        save("put back ${place.photo.value} in ${place.album.value}", true) { places.change(place.album) { it + place.photo } }

    override suspend fun rename(id: AlbumId, name: String): SaveResult<Boolean> = save("rename ${id.value} to $name", true) { places.rename(id, name) }

    override suspend fun delete(id: AlbumId): SaveResult<Boolean> = save("delete ${id.value}", true) { places.delete(id) }

    private fun <T> save(call: String, value: T, change: () -> Unit): SaveResult<T> {
        calls += call
        if (full) return SaveResult.DiskFull
        change()
        snapshot.update { places.shownIn(it).copy(version = it.version + 1) }
        return SaveResult.Ok(value)
    }
}

/** An album holding the photos with these ids. */
fun album(id: Long, name: String, vararg photos: Long) = Album(AlbumId(id), name, photos.map(::PhotoId).toSet())

/** This library with [albums] in it. */
fun LibrarySnapshot.with(vararg albums: Album): LibrarySnapshot = copy(albums = albums.associateBy { it.id })

/** A folder of the left-out list holding images with the given ids and file names. */
fun leftOutFolder(id: Long, heading: String, place: String, vararg images: Pair<Long, String>) =
    LeftOutFolder(FolderId(id), heading, place, images.map { (image, name) -> LeftOutItem(PhotoId(image), name) })

/** Everything a test wants to drive the whole window content. */
class Rig(
    val tracking: FakeTracking = FakeTracking(),
    val welcome: FakeWelcome = FakeWelcome(),
    val lock: MutableStateFlow<LockState> = MutableStateFlow(LockState.Idle),
    val snapshot: MutableStateFlow<LibrarySnapshot> = MutableStateFlow(snapshotOf(1)),
    val store: FakeStore = FakeStore(),
    var clock: Clock = Clock { Instant.EPOCH },
    val pictures: FakePictures = FakePictures(),
    val sharing: FakeSharing = FakeSharing(),
    val picker: FakePicker = FakePicker(),
    val adding: FakeAdding = FakeAdding(),
    val outcomes: MutableSharedFlow<LockOutcome> = MutableSharedFlow(extraBufferCapacity = 16),
    showBy: ShowBy = ShowBy.FOLDER,
    explainFullWindow: Boolean = true,
    leftOut: List<LeftOutFolder> = emptyList(),
    fileNames: Map<Long, String> = emptyMap(),
) {
    val review = FakeReview(leftOut, pictures)
    private val facts = FakeFacts(fileNames) { snapshot.value }
    private val places = FakeAlbumPlaces(snapshot.value.albums.values)
    val marks = FakeMarks(snapshot, review, places, facts::nameOf)
    val albums = FakeAlbums(snapshot, places)
    val settingsFile = FakeSettings(showBy, explainFullWindow)
    val naming = FakeNaming(snapshot)
    val stopping = FakeStopping(snapshot, review, places)
    val gone = FakeGone(snapshot, review, places, pictures)

    /** The files of these photos or images are deleted: opening, showing and copying find nothing. */
    fun deleteFiles(vararg ids: Long) { pictures.notThere += ids.map(::PhotoId) }

    /** The looks asked for with the button. Each puts the lock on, as the work queue does; [lookEnds] ends it. */
    val looks: MutableList<LockJob> = java.util.Collections.synchronizedList(mutableListOf())
    private val lockJobs = LockJobs { job ->
        looks += job
        lock.value = LockState.Locked(job.kind, 0, 0, clock.now())
    }

    fun parts(startOnWelcome: Boolean) = UiParts(
        tracking, adding, naming, stopping, picker, UpperCaseUtf16PathKeys, welcome, lock, lockJobs, outcomes, snapshot, store, testDispatchers(),
        Clock { clock.now() }, startOnWelcome, pictures, facts, sharing, gone, TargetSize.FitWithin(1920, 1080),
        runBlocking { Prefs.load(settingsFile) }, review, marks, albums,
    )
}

/** A clock that reads the test's virtual time, so the lock's age follows [DesktopComposeUiTest.mainClock]. */
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
fun DesktopComposeUiTest.virtualClock(): Clock = Clock { Instant.EPOCH.plusMillis(mainClock.currentTime) }

fun lockedAt(millis: Long, done: Int = 0, total: Int = 0, kind: LockKind = LockKind.FIRST_SCAN) =
    LockState.Locked(kind, done, total, Instant.EPOCH.plusMillis(millis))

/**
 * Ends a look for new photos in [rig] as the work queue does: [after] is the library first, then the lock goes, then the outcome comes.
 * [wentAway] are the photos their files took away, [changed] those read again, and [notReached] the chosen folders it couldn't look in.
 */
fun lookEnds(
    rig: Rig, after: LibrarySnapshot = rig.snapshot.value, wentAway: List<PhotoSummary> = emptyList(), changed: Set<Long> = emptySet(),
    newPhotos: Int = 0, newLeftOut: Int = 0, notReached: Set<Long> = emptySet(),
) {
    val before = rig.snapshot.value.version
    rig.snapshot.value = after
    rig.lock.value = LockState.Idle
    val result = ScanResult.Finished(
        emptyList(), emptyList(), newPhotos, 0, newLeftOut = newLeftOut, notReached = notReached.map(::TrackedFolderId).toSet(),
    )
    val change = LibraryChange(before, after, wentAway, changed.map(::PhotoId).toSet())
    check(rig.outcomes.tryEmit(LockOutcome.Finished(LockJob.LookForNewPhotos, result, change)))
}

// Snapshot builders. All folders sit on one drive.

val snapshotDrive = DriveIdentity("D1")

fun trackedFolder(id: Long, path: String, name: String, reachedByOuter: Boolean = false) =
    TrackedFolder(TrackedFolderId(id), snapshotDrive, path, UpperCaseUtf16PathKeys.keyOf(path), name, reachedByOuter)

fun folderNode(id: Long, path: String, parent: Long? = null) =
    FolderNode(FolderId(id), snapshotDrive, path, UpperCaseUtf16PathKeys.keyOf(path), parent?.let { FolderId(it) })

fun photoSummary(id: Long, folder: Long, fileName: String, takenAt: LocalDateTime? = null, camera: Camera = Camera.NOT_RECORDED) =
    PhotoSummary(PhotoId(id), FolderId(folder), fileName, UpperCaseUtf16PathKeys.keyOf(fileName), takenAt, camera)

fun snapshotOf(
    version: Long,
    tracked: List<TrackedFolder> = emptyList(),
    folders: List<FolderNode> = emptyList(),
    photos: List<PhotoSummary> = emptyList(),
    leftOut: Int = 0,
) = LibrarySnapshot(version, photos.associateBy { it.id }, folders.associateBy { it.id }, tracked, leftOut)

// ---- Driving the window content ----

/** Shows the whole window content in [appearance]. */
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
fun DesktopComposeUiTest.showApp(rig: Rig, startOnWelcome: Boolean, appearance: Appearance = Appearance.DEFAULT) {
    setContent { photopher.ui.app.PhotopherApp(rig.parts(startOnWelcome), appearance) }
}

/**
 * Lets frames and other threads' work go on until [condition] holds. For tests that stopped the clock's automatic
 * advance (the busy sign's spinner never lets the app go idle), where waiting for idle would wait for ever.
 */
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
fun DesktopComposeUiTest.awaitUntil(what: String, timeoutMillis: Long = 15_000, condition: () -> Boolean) {
    val end = System.currentTimeMillis() + timeoutMillis
    while (true) {
        mainClock.advanceTimeByFrame()
        if (condition()) return
        check(System.currentTimeMillis() < end) { "timed out waiting for: $what" }
        Thread.sleep(15)
    }
}

/** True when some node shows text starting with [text]. */
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
fun DesktopComposeUiTest.shows(text: String, substring: Boolean = false): Boolean =
    onAllNodes(androidx.compose.ui.test.hasText(text, substring = substring), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

/** Runs [body] with [locale] as the default and puts the old one back, so one test's language never leaks into the next. */
fun <T> withDefaultLocale(locale: java.util.Locale, body: () -> T): T {
    val saved = java.util.Locale.getDefault()
    java.util.Locale.setDefault(locale)
    try {
        return body()
    } finally {
        java.util.Locale.setDefault(saved)
    }
}

/** A solid red JPEG the real preview decoder can read: easy to find among the pixels of a screenshot. */
fun redJpeg(edge: Int = 240): ByteArray = org.jetbrains.skia.Surface.makeRasterN32Premul(edge, edge).use { surface ->
    surface.canvas.clear(0xFFFF0000.toInt())
    surface.makeImageSnapshot().use { checkNotNull(it.encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 95)).bytes }
}

/** A store that already holds a red preview for each of [ids]. */
fun FakeStore.withRedPreviews(vararg ids: Long): FakeStore {
    for (id in ids) {
        val photo = PhotoId(id)
        previews[photo] = StoredPreview(photo, LocationKey("key-$id"), Fingerprint(1, 1), redJpeg())
    }
    return this
}

/** How many pixels of the window are (nearly) pure red: what the red previews look like once drawn. */
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
fun DesktopComposeUiTest.redPixels(): Int {
    val map = onRoot().captureToImage().toPixelMap()
    var count = 0
    for (y in 0 until map.height) for (x in 0 until map.width) {
        val c = map[x, y]
        if (c.red > 0.8f && c.green < 0.25f && c.blue < 0.25f) count++
    }
    return count
}

/** A snapshot with tracked folders that each hold [photosPerFolder] photos, ids counting up from 1. */
fun libraryOf(version: Long, names: List<String>, photosPerFolder: Int): LibrarySnapshot {
    val tracked = names.mapIndexed { i, name -> trackedFolder(i + 1L, "C:\\Photos\\folder$i", name) }
    val folders = names.indices.map { i -> folderNode(i + 1L, "C:\\Photos\\folder$i") }
    val photos = names.indices.flatMap { i ->
        (0 until photosPerFolder).map { n ->
            photoSummary(i * 1000L + n + 1, i + 1L, "p$n.jpg", LocalDateTime.of(2024, 1, 1, 12, 0).plusDays(n.toLong()))
        }
    }
    return snapshotOf(version, tracked, folders, photos)
}

/** The names of the composables that ran during [body]. */
@OptIn(InternalComposeTracingApi::class)
fun compositionsDuring(body: () -> Unit): List<String> {
    val names = java.util.Collections.synchronizedList(mutableListOf<String>())
    var on = true
    Composer.setTracer(object : CompositionTracer {
        override fun isTraceInProgress() = on
        override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) { names += info }
        override fun traceEventEnd() = Unit
    })
    try { body() } finally { on = false }
    return names.toList()
}
