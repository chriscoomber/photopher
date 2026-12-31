package photopher.services.scan

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.yield
import photopher.core.concurrency.AppDispatchers
import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.library.AppState
import photopher.core.library.ChangeSet
import photopher.core.library.LibraryContents
import photopher.core.library.TrackedFolder
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.PixelSize
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PhotoId
import photopher.core.photo.IdentityDetails
import photopher.core.photo.Presence
import photopher.core.photo.RecordedSigns
import photopher.core.photo.Verdict
import photopher.core.library.PhotoSummary
import photopher.core.place.FolderId
import photopher.core.place.covers
import photopher.core.scan.WalkFindings
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.place.PathKey
import photopher.core.place.PathKeyPolicy
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AllowedPlaces
import photopher.core.ports.AnalysisResult
import photopher.core.ports.AnalyzerReadiness
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.ChoiceMade
import photopher.core.ports.DecodeResult
import photopher.core.ports.Clock
import photopher.core.ports.DecodeRoute
import photopher.core.ports.DriveDetails
import photopher.core.ports.DriveInfo
import photopher.core.ports.FileSystemPort
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.ImageDecoder
import photopher.core.ports.ImageRecord
import photopher.core.ports.ImageCounts
import photopher.core.ports.KnownFolder
import photopher.core.ports.KnownFolders
import photopher.core.ports.LeftOutImage
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import photopher.core.ports.PhotoAnalyzer
import photopher.core.ports.PreviewSource
import photopher.core.ports.RenderResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.SeeThroughCheck
import photopher.core.ports.SeeThroughLook
import photopher.core.ports.StoredFile
import photopher.core.ports.StoredPreview
import photopher.core.ports.TargetSize
import photopher.core.ports.ThumbResult
import photopher.core.ports.ThumbnailMaker
import photopher.core.ports.ThumbnailStore
import photopher.core.ports.CatalogImage
import photopher.core.ports.CatalogIdentity
import photopher.core.scan.SkippedItem
import photopher.core.tracking.NewTrackedFolder
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDateTime
import java.util.Collections

/**
 * Content markers the fake readers and decoder react to. A file's identity details can be set in its content
 * with `date=<ISO local date-time>`, `make=<text>` and `model=<text>` parts separated by ';', or [UNDATED] for no
 * date; anything not set is 2020-01-01T00:00, "M" and "N", and an empty make or model is none.
 */
object Content {
    const val DAMAGED = "DAMAGED"
    const val UNDECODABLE = "UNDECODABLE"
    const val HEIC = "HEIC"
    const val UNDATED = "UNDATED"

    /** A part that says the image marks itself as a screenshot; it is left out when it also has no make or model. */
    const val SCREENSHOT = "SCREENSHOT"

    /** A part that makes the image a 128 pixel square whose header says it may be see-through. */
    const val MAY_BE_SEE_THROUGH = "MAY_BE_SEE_THROUGH"

    /** A part that says a look at such an image finds no see-through pixel. */
    const val SOLID = "SOLID"

    /** Content whose recorded details are [date] (null: none), [make] and [model], made distinct by [tag]. */
    fun withDetails(tag: String, date: String? = "2020-01-01T00:00", make: String = "M", model: String = "N"): String =
        "$tag;" + (if (date == null) UNDATED else "date=$date") + ";make=$make;model=$model"
}

/**
 * An in-memory folder tree. Records every read, listing and attribute call.
 *
 * With [allowed] set it plays the guarded file port: listing or reading outside the allowed places gives
 * Refused, and attributes are never guarded. Links, entries stored only online and folders stored only
 * online answer as the real guard does.
 */
class FakeTree(private val allowed: AllowedPlaces? = null) : FileSystemPort {
    private class Node(val kind: EntryKind, var bytes: ByteArray, var modified: Long) {
        var hidden = false
        var system = false
        var onlineOnly = false
    }

    private val nodes = linkedMapOf<Path, Node>()
    val reads: MutableList<Path> = Collections.synchronizedList(mutableListOf())
    val lists: MutableList<Path> = Collections.synchronizedList(mutableListOf())
    val attributeCalls: MutableList<Path> = Collections.synchronizedList(mutableListOf())
    val readThreads: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private val unlistable = mutableSetOf<Path>()
    private val unreadable = mutableSetOf<Path>()
    private val failedLists = mutableSetOf<Path>()
    private val failedReads = mutableSetOf<Path>()
    private val refusedLists = mutableSetOf<Path>()
    private val refusedReads = mutableSetOf<Path>()
    /** What asking for the attributes of these paths gives instead. */
    val attributesProblem = mutableMapOf<Path, FileResult<Nothing>>()
    var onRead: suspend (Path) -> Unit = {}
    var onList: suspend (Path) -> Unit = {}
    var onAttributes: suspend (Path) -> Unit = {}

    fun dir(path: Path): Path = path.also { nodes[it] = Node(EntryKind.DIRECTORY, ByteArray(0), 0) }

    fun link(path: Path): Path = path.also { nodes[it] = Node(EntryKind.LINK, ByteArray(0), 0) }

    fun file(path: Path, content: String = "photo", modified: Long = 1000): Path =
        path.also { nodes[it] = Node(EntryKind.FILE, content.toByteArray(), modified) }

    fun change(path: Path, content: String, modified: Long) {
        nodes.getValue(path).apply { bytes = content.toByteArray(); this.modified = modified }
    }

    /** Takes the entry itself away (anything stored below it stays, but is no longer reachable by listing). */
    fun remove(path: Path) { nodes.remove(path) }

    fun hidden(path: Path): Path = path.also { nodes.getValue(it).hidden = true }
    fun visible(path: Path): Path = path.also { nodes.getValue(it).apply { hidden = false; system = false } }
    fun system(path: Path): Path = path.also { nodes.getValue(it).system = true }
    fun onlineOnly(path: Path): Path = path.also { nodes.getValue(it).onlineOnly = true }

    fun cannotList(path: Path) { unlistable.add(path) }
    fun cannotRead(path: Path) { unreadable.add(path) }
    /** Listing this folder fails for a reason other than permission. */
    fun failList(path: Path) { failedLists.add(path) }
    /** Reading this file fails for a reason other than permission. */
    fun failRead(path: Path) { failedReads.add(path) }
    /** Listing this folder is refused, as the guard does outside the allowed places. */
    fun refuseList(path: Path) { refusedLists.add(path) }
    /** Reading this file is refused, as the guard does outside the allowed places. */
    fun refuseRead(path: Path) { refusedReads.add(path) }

    private fun entryOf(path: Path, node: Node) =
        DirEntry(
            path.fileName?.toString() ?: path.toString(), node.kind, node.bytes.size.toLong(), node.modified,
            hidden = node.hidden, system = node.system, onlineOnly = node.onlineOnly,
        )

    override suspend fun list(dir: Path): ListResult {
        lists.add(dir)
        onList(dir)
        if (allowed != null && !allowed.allows(dir)) return ListResult.Refused
        if (dir in refusedLists) return ListResult.Refused
        if (dir in unlistable) return ListResult.NotAllowed
        if (dir in failedLists) return ListResult.Failed("the fake tree was told to fail")
        val node = nodes[dir]
        if (node?.kind != EntryKind.DIRECTORY) return ListResult.Absent
        if (node.onlineOnly) return ListResult.OnlineOnlyFolder
        return ListResult.Listed(nodes.filterKeys { it.parent == dir }.map { (path, child) -> entryOf(path, child) })
    }

    override suspend fun attributes(path: Path): FileResult<DirEntry> {
        attributeCalls.add(path)
        onAttributes(path)
        attributesProblem[path]?.let { return it }
        return nodes[path]?.let { FileResult.Ok(entryOf(path, it)) } ?: FileResult.Absent
    }

    override suspend fun read(path: Path): FileResult<ByteArray> {
        readThreads.add(Thread.currentThread().name)
        reads.add(path)
        onRead(path)
        if (allowed != null && !allowed.allows(path)) return FileResult.Refused
        if (path in refusedReads) return FileResult.Refused
        if (path in unreadable) return FileResult.NotAllowed
        if (path in failedReads) return FileResult.Failed("the fake tree was told to fail")
        val node = nodes[path] ?: return FileResult.Absent
        if (node.kind == EntryKind.LINK || node.onlineOnly) return FileResult.Absent
        return FileResult.Ok(node.bytes.copyOf())
    }
}

private fun text(bytes: ByteArray) = String(bytes)

class FakeMetadata : MetadataReader {
    override val detailsVersion = 7
    val threads: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    override suspend fun read(bytes: ByteArray): MetadataResult {
        threads.add(Thread.currentThread().name)
        val content = text(bytes)
        if (content.startsWith(Content.DAMAGED)) return MetadataResult.Damaged
        val format = if (content.startsWith(Content.HEIC)) ImageFormat.HEIC else ImageFormat.JPEG
        val parts = content.split(';').associate { part -> part.substringBefore('=') to part.substringAfter('=', "") }
        val date = if (Content.UNDATED in parts) null else parts["date"]?.let(LocalDateTime::parse) ?: LocalDateTime.of(2020, 1, 1, 0, 0)
        val camera = Camera((parts["make"] ?: "M").ifEmpty { null }, (parts["model"] ?: "N").ifEmpty { null })
        val mayBeSeeThrough = Content.MAY_BE_SEE_THROUGH in parts
        val signs = RecordedSigns(markedAsScreenshot = Content.SCREENSHOT in parts, hasTransparency = mayBeSeeThrough)
        val size = if (mayBeSeeThrough) PixelSize(128, 128) else null
        return MetadataResult.Read(format, PhotoDetails(date, camera, Orientation.NORMAL, size), signs)
    }
}

/** Finds an image see-through unless its content says otherwise; records what it was asked to look at. */
class FakeSeeThroughCheck : SeeThroughCheck {
    val looked: MutableList<String> = Collections.synchronizedList(mutableListOf())

    override suspend fun look(bytes: ByteArray): SeeThroughLook {
        val content = text(bytes)
        looked.add(content)
        return when {
            content.startsWith(Content.UNDECODABLE) -> SeeThroughLook.UNREADABLE
            Content.SOLID in content.split(';') -> SeeThroughLook.SOLID
            else -> SeeThroughLook.SEE_THROUGH
        }
    }
}

class FakeDecoder : ImageDecoder {
    val threads: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    val targets: MutableList<TargetSize> = Collections.synchronizedList(mutableListOf())
    val pictures: MutableList<RgbaPicture> = Collections.synchronizedList(mutableListOf())
    var onDecoded: suspend () -> Unit = {}

    override suspend fun decode(bytes: ByteArray, orientation: Orientation, target: TargetSize): DecodeResult {
        threads.add(Thread.currentThread().name)
        targets.add(target)
        val content = text(bytes)
        onDecoded()
        if (content.startsWith(Content.UNDECODABLE)) return DecodeResult.Damaged
        val picture = RgbaPicture(1, 1, bytes.copyOf(4).also { it[0] = bytes.size.toByte() })
        pictures.add(picture)
        return DecodeResult.Decoded(picture, if (content.startsWith(Content.HEIC)) DecodeRoute.HEIC_THUMBNAIL else DecodeRoute.JPEG_FULL)
    }
}

/** Renders the picture's own bytes as the "JPEG", so a preview can be matched to its picture. */
class FakeThumbnails : ThumbnailMaker {
    val threads: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    override suspend fun make(source: PreviewSource): ThumbResult = error("not used by the pipeline")

    override suspend fun render(picture: RgbaPicture): RenderResult {
        threads.add(Thread.currentThread().name)
        return RenderResult.Rendered(picture.rgba.copyOf())
    }
}

class FakeAnalyzer(private val outcome: () -> AnalysisResult = { AnalysisResult.Done }) : PhotoAnalyzer {
    val seen: MutableList<RgbaPicture> = Collections.synchronizedList(mutableListOf())
    val threads: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    var throwing = false

    override suspend fun prepare() = AnalyzerReadiness.Ready
    override suspend fun analyze(picture: RgbaPicture): AnalysisResult {
        threads.add(Thread.currentThread().name)
        seen.add(picture)
        if (throwing) error("analyzer broke")
        return outcome()
    }
    override fun close() {}
}

/** The catalog's rows in memory. Hooks let tests cancel or fill the disk at exact moments. */
class FakeCatalog(private val pathKeys: PathKeyPolicy = UpperCaseUtf16PathKeys) : CatalogReader, CatalogWriter {
    class Row(val id: PhotoId, var record: ImageRecord, val folder: String, val name: String, val drive: DriveIdentity) {
        var presence: Presence = Presence.PRESENT

        /** The user's own choice, which wins over the record's verdict. */
        var choice: Verdict? = null
        val verdict: Verdict get() = choice ?: record.autoVerdict
    }

    /** One call of replaceSkippedItems. */
    data class SkippedWrite(
        val drive: DriveIdentity, val under: String, val except: List<String>, val items: List<SkippedItem>, val foundAtMillis: Long,
    )

    /** One call of addTrackedFolders. */
    data class TrackedWrite(
        val folders: List<NewTrackedFolder>,
        val completingWelcome: Boolean,
        val reachedByOuterChanges: Map<TrackedFolderId, Boolean> = emptyMap(),
    )

    private val rows = linkedMapOf<Pair<String, String>, Row>()
    private var nextId = 1L
    private var nextTrackedId = 1L
    private val tracked = mutableListOf<TrackedFolder>()
    val batches: MutableList<List<ImageAtLocation>> = Collections.synchronizedList(mutableListOf())
    /** The chainFrom of each putImagesAt call, in order. */
    val chains: MutableList<String> = Collections.synchronizedList(mutableListOf())
    val queriedFolders: MutableList<String> = Collections.synchronizedList(mutableListOf())
    val skippedWrites: MutableList<SkippedWrite> = Collections.synchronizedList(mutableListOf())
    val trackedWrites: MutableList<TrackedWrite> = Collections.synchronizedList(mutableListOf())
    /** The changes of each setReachedByOuter call, in order. */
    val reachedWrites: MutableList<Map<TrackedFolderId, Boolean>> = Collections.synchronizedList(mutableListOf())
    var diskFullOnReached = false
    /** Each renameTrackedFolder call that found its folder: the folder, its new name and that name's key. */
    val folderRenames: MutableList<Triple<TrackedFolderId, String, String>> = Collections.synchronizedList(mutableListOf())
    /** The findings of each markMissing call, in order. */
    val missingWrites: MutableList<WalkFindings> = Collections.synchronizedList(mutableListOf())
    /** What each committed write changed, as the real catalog would announce it. */
    val changeSets: MutableList<ChangeSet> = Collections.synchronizedList(mutableListOf())
    var diskFullOnMissing = false
    var welcomeCompletions = 0
    var loadLibraryCalls = 0
    var trackedFoldersCalls = 0
    var appStateCalls = 0
    /** What the Welcome and started-again flags currently are. */
    var appState = AppState(welcomeCompleted = false, startedAgain = false)
    /** What loadLibrary gives; null gives no photos, no folders and the tracked folders of this fake. */
    var contents: LibraryContents? = null
    var diskFull = false
    var diskFullOnSkippedItems = false
    /** Fills the disk for addTrackedFolders and completeWelcome. */
    var diskFullOnTrackedFolders = false
    /** Runs at the start of each batch write, before anything is committed. */
    var beforeCommit: suspend (batchNumber: Int) -> Unit = {}
    /** Runs after a batch is committed. */
    var afterCommit: suspend (batchNumber: Int) -> Unit = {}
    /** Runs inside addTrackedFolders, before it commits. */
    var onAddTrackedFolders: suspend (List<NewTrackedFolder>) -> Unit = {}

    override val changes: MutableSharedFlow<ChangeSet> = MutableSharedFlow(extraBufferCapacity = 64)

    fun allRows(): List<Row> = rows.values.toList()
    fun rowById(id: PhotoId): Row? = rows.values.firstOrNull { it.id == id }
    fun rowOf(folder: String, name: String): Row? = rows[pathKeys.keyOf(folder).value to pathKeys.keyOf(name).value]

    /** Puts tracked folders in the catalog as if they had been added earlier. */
    fun seedTracked(vararg folders: TrackedFolder) {
        tracked.addAll(folders)
        nextTrackedId = maxOf(nextTrackedId, (folders.maxOfOrNull { it.id.value } ?: 0) + 1)
    }

    override suspend fun putImagesAt(chainFrom: String, items: List<ImageAtLocation>): SaveResult<List<PhotoId>> {
        yield()
        val number = batches.size + 1
        beforeCommit(number)
        yield()
        if (diskFull) return SaveResult.DiskFull
        batches.add(items)
        chains.add(chainFrom)
        val added = mutableListOf<PhotoId>()
        val changed = mutableListOf<PhotoId>()
        val returned = mutableListOf<PhotoId>()
        val replaced = mutableListOf<PhotoId>()
        val ids = items.map { item ->
            val key = pathKeys.keyOf(item.location.folderPath).value to pathKeys.keyOf(item.location.fileName).value
            item.replacing?.let { old -> rows.entries.removeIf { it.value.id == old }; replaced += old }
            val existing = rows[key]
            if (existing != null) {
                existing.record = item.record
                if (existing.presence == Presence.MISSING) returned += existing.id else changed += existing.id
                existing.presence = Presence.PRESENT
                existing.id
            } else {
                PhotoId(nextId++).also { rows[key] = Row(it, item.record, item.location.folderPath, item.location.fileName, item.location.drive); added += it }
            }
        }
        val leftOut = ids.filter { checkNotNull(rowById(it)).verdict == Verdict.LEFT_OUT }.distinct()
        val notPhotos = ids.filter { checkNotNull(rowById(it)).verdict == Verdict.NOT_PHOTO }.toSet()
        changeSets += ChangeSet(
            photosAdded = (added - leftOut).map { summaryOf(it) }, photosChanged = (changed - leftOut - notPhotos).map { summaryOf(it) },
            photosReturned = (returned - leftOut - notPhotos).map { summaryOf(it) }, photosReplaced = replaced, imagesLeftOut = leftOut,
        )
        afterCommit(number)
        return SaveResult.Ok(ids)
    }

    override suspend fun addTrackedFolders(
        folders: List<NewTrackedFolder>, completingWelcome: Boolean, reachedByOuterChanges: Map<TrackedFolderId, Boolean>,
    ): SaveResult<List<TrackedFolderId>> {
        onAddTrackedFolders(folders)
        if (diskFullOnTrackedFolders) return SaveResult.DiskFull
        trackedWrites.add(TrackedWrite(folders, completingWelcome, reachedByOuterChanges))
        applyReached(reachedByOuterChanges)
        val ids = folders.map { new ->
            TrackedFolderId(nextTrackedId++).also {
                tracked.add(TrackedFolder(it, new.drive.identity, new.path, pathKeys.keyOf(new.path), new.name, new.reachedByOuter))
            }
        }
        if (completingWelcome) appState = AppState(welcomeCompleted = true, startedAgain = false)
        return SaveResult.Ok(ids)
    }

    override suspend fun setReachedByOuter(changes: Map<TrackedFolderId, Boolean>): SaveResult<Unit> {
        yield()
        if (diskFullOnReached) return SaveResult.DiskFull
        reachedWrites.add(changes)
        applyReached(changes)
        return SaveResult.Ok(Unit)
    }

    override suspend fun renameTrackedFolder(id: TrackedFolderId, name: String, nameKey: String): SaveResult<Boolean> {
        yield()
        if (diskFullOnTrackedFolders) return SaveResult.DiskFull
        val index = tracked.indexOfFirst { it.id == id }
        if (index < 0) return SaveResult.Ok(false)
        tracked[index] = tracked[index].copy(name = name)
        folderRenames.add(Triple(id, name, nameKey))
        return SaveResult.Ok(true)
    }

    /** Each folder forgotten, in order; the fake drops its row only. */
    val forgotten: MutableList<TrackedFolderId> = Collections.synchronizedList(mutableListOf())

    /** Runs inside forgetTrackedFolder, before it commits. */
    var onForget: () -> Unit = {}

    override suspend fun forgetTrackedFolder(id: TrackedFolderId): SaveResult<Boolean> {
        yield()
        onForget()
        if (diskFullOnTrackedFolders) return SaveResult.DiskFull
        if (!tracked.removeIf { it.id == id }) return SaveResult.Ok(false)
        forgotten.add(id)
        return SaveResult.Ok(true)
    }

    /** What anyChoiceUnder answers, and each call of it: the root and the places left out of the question. */
    var choicesMade = false
    val choiceQuestions: MutableList<Pair<String, List<String>>> = Collections.synchronizedList(mutableListOf())

    override suspend fun anyChoiceUnder(drive: DriveIdentity, root: String, except: List<String>): Boolean {
        choiceQuestions.add(root to except)
        return choicesMade
    }

    /** Each call of [linkInnerFolders]: the outer folder's path and the inner ones linked under it. */
    val links = java.util.concurrent.ConcurrentLinkedQueue<Pair<String, List<String>>>()

    override suspend fun linkInnerFolders(drive: DriveIdentity, outer: String, inners: List<String>): SaveResult<Unit> {
        yield()
        links.add(outer to inners)
        return SaveResult.Ok(Unit)
    }

    private fun applyReached(changes: Map<TrackedFolderId, Boolean>) {
        val changed = tracked.filter { folder -> changes[folder.id]?.let { it != folder.reachedByOuter } == true }
        changed.forEach { folder -> tracked[tracked.indexOf(folder)] = folder.copy(reachedByOuter = changes.getValue(folder.id)) }
        if (changed.isNotEmpty()) changeSets += ChangeSet(trackedFoldersChanged = changed.map { it.copy(reachedByOuter = changes.getValue(it.id)) })
    }

    override suspend fun leftOutImages(also: Set<PhotoId>): List<LeftOutImage> = error("the scanner never lists left-out images")

    override suspend fun imageCountsUnder(drive: DriveIdentity, root: String, except: List<String>): ImageCounts {
        val rootKey = pathKeys.keyOf(root)
        val exceptKeys = except.map { pathKeys.keyOf(it) }
        val covered = rows.values.filter { row ->
            val key = pathKeys.keyOf(row.folder)
            row.presence == Presence.PRESENT && rootKey.covers(key) && exceptKeys.none { it.covers(key) }
        }
        return ImageCounts(
            photos = covered.count { it.verdict == Verdict.PHOTO },
            leftOut = covered.count { it.verdict == Verdict.LEFT_OUT },
        )
    }

    override suspend fun completeWelcome(): SaveResult<Unit> {
        if (diskFullOnTrackedFolders) return SaveResult.DiskFull
        welcomeCompletions++
        appState = AppState(welcomeCompleted = true, startedAgain = false)
        return SaveResult.Ok(Unit)
    }

    override suspend fun replaceSkippedItems(
        drive: DriveIdentity, under: String, except: List<String>, items: List<SkippedItem>, foundAtMillis: Long,
    ): SaveResult<Unit> {
        yield()
        if (diskFullOnSkippedItems) return SaveResult.DiskFull
        skippedWrites.add(SkippedWrite(drive, under, except, items, foundAtMillis))
        return SaveResult.Ok(Unit)
    }

    private fun summaryOf(id: PhotoId): PhotoSummary {
        val row = checkNotNull(rowById(id))
        return PhotoSummary(id, FolderId(0), row.name, pathKeys.keyOf(row.name), row.record.details.takenAt, row.record.details.camera)
    }

    override suspend fun chooseImages(ids: List<PhotoId>, from: Verdict, choice: Verdict): SaveResult<List<ChoiceMade>> = error("the scanner makes no choices")

    override suspend fun undoChoices(choices: List<ChoiceMade>): SaveResult<Boolean> = error("the scanner makes no choices")

    override suspend fun markMissing(drive: DriveIdentity, findings: WalkFindings): SaveResult<List<PhotoId>> {
        yield()
        if (diskFullOnMissing) return SaveResult.DiskFull
        missingWrites.add(findings)
        val rootKey = pathKeys.keyOf(findings.root)
        val listed = findings.listedFolders.map { pathKeys.keyOf(it) }.toSet()
        val keep = findings.keep.map { pathKeys.keyOf(it) }
        val made = rows.values.filter { row ->
            val folderKey = pathKeys.keyOf(row.folder)
            row.presence == Presence.PRESENT && rootKey.covers(folderKey) && keep.none { it.covers(folderKey) } &&
                (folderKey !in listed || row.id in findings.notFound)
        }
        made.forEach { it.presence = Presence.MISSING }
        if (made.isNotEmpty()) changeSets += ChangeSet(photosMadeMissing = made.map { it.id })
        return SaveResult.Ok(made.map { it.id })
    }

    override suspend fun markFoundGone(id: PhotoId): SaveResult<Boolean> {
        yield()
        if (diskFullOnMissing) return SaveResult.DiskFull
        val row = rowById(id)?.takeIf { it.presence == Presence.PRESENT } ?: return SaveResult.Ok(false)
        row.presence = Presence.MISSING
        changeSets += ChangeSet(photosFoundGone = listOf(id))
        return SaveResult.Ok(true)
    }

    override suspend fun image(id: PhotoId): CatalogImage? =
        rowById(id)?.let { CatalogImage(it.id, ImageLocation(it.drive, it.folder, it.name), it.presence, it.record, it.choice) }

    override suspend fun storedFilesIn(drive: DriveIdentity, folderPath: String): List<StoredFile> {
        queriedFolders.add(folderPath)
        val folderKey = pathKeys.keyOf(folderPath).value
        return rows.filterKeys { it.first == folderKey }.values.map {
            StoredFile(it.id, PathKey(pathKeys.keyOf(it.name).value), it.record.fingerprint, it.presence, IdentityDetails.of(it.record.details), it.verdict, it.choice)
        }
    }

    override suspend fun loadLibrary(): LibraryContents {
        loadLibraryCalls++
        return contents ?: LibraryContents(emptyList(), emptyList(), tracked.sortedBy { it.id.value })
    }

    override suspend fun trackedFolders(): List<TrackedFolder> {
        trackedFoldersCalls++
        return tracked.sortedBy { it.id.value }
    }

    override suspend fun appState(): AppState {
        appStateCalls++
        return appState
    }
}

class FakePreviews : ThumbnailStore {
    /** The stored previews by photo. */
    val byId = linkedMapOf<PhotoId, StoredPreview>()
    private val storedFlow = MutableSharedFlow<Set<PhotoId>>(extraBufferCapacity = 64)
    override val stored: SharedFlow<Set<PhotoId>> get() = storedFlow
    val batches: MutableList<List<StoredPreview>> = Collections.synchronizedList(mutableListOf())
    val queries: MutableList<Collection<PhotoId>> = Collections.synchronizedList(mutableListOf())
    var diskFull = false
    var beforeCommit: suspend (batchNumber: Int) -> Unit = {}
    var afterCommit: suspend (batchNumber: Int) -> Unit = {}

    override suspend fun put(preview: StoredPreview): SaveResult<Unit> {
        if (diskFull) return SaveResult.DiskFull
        byId[preview.photoId] = preview
        return SaveResult.Ok(Unit)
    }

    override suspend fun remove(ids: Collection<PhotoId>): SaveResult<Unit> {
        ids.forEach(byId::remove)
        return SaveResult.Ok(Unit)
    }

    override suspend fun get(id: PhotoId): StoredPreview? = byId[id]

    override suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit> {
        yield()
        val number = batches.size + 1
        beforeCommit(number)
        yield()
        if (diskFull) return SaveResult.DiskFull
        batches.add(previews)
        previews.forEach { byId[it.photoId] = it }
        storedFlow.emit(previews.map { it.photoId }.toSet())
        afterCommit(number)
        return SaveResult.Ok(Unit)
    }

    override suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint> {
        queries.add(ids.toList())
        return ids.mapNotNull { id -> byId[id]?.let { id to it.fingerprint } }.toMap()
    }
}

fun dispatchersOf(one: CoroutineDispatcher) = AppDispatchers(one, one, one, one, one)

/** A clock that always says [millis] after the epoch. */
fun clockAt(millis: Long) = Clock { Instant.ofEpochMilli(millis) }

/**
 * Drive details by path. The default answer is one drive for every path; tests replace [answer] to
 * say a path has no readable drive or another identity.
 */
class FakeDrives(var answer: (Path) -> DriveDetails? = { DriveDetails(DriveIdentity("test-drive"), "Label") }) : DriveInfo {
    val asked: MutableList<Path> = Collections.synchronizedList(mutableListOf())
    var onDriveAt: suspend (Path) -> Unit = {}
    /** The paths this fake calls drive tops. */
    var driveTops: Set<Path> = emptySet()

    override suspend fun isDriveTop(path: Path): Boolean = path in driveTops

    override suspend fun driveAt(path: Path): DriveDetails? {
        asked.add(path)
        onDriveAt(path)
        return answer(path)
    }
}

/** The known folders the "system" reports, in the order given. */
class FakeKnownFolders(var folders: List<KnownFolder> = emptyList(), var syncRoots: List<Path> = emptyList()) : KnownFolders {
    /** Runs at the start of suggested(); a test makes it slow or never finish. */
    var onSuggested: suspend () -> Unit = {}

    override suspend fun suggested(): List<KnownFolder> {
        onSuggested()
        return folders
    }

    override suspend fun syncRoots(): List<Path> = syncRoots

    override suspend fun pictures(): Path? = folders.firstOrNull { it.kind == photopher.core.ports.KnownFolderKind.PICTURES }?.path
}
