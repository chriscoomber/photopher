package photopher.services.scan

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.yield
import photopher.core.concurrency.AppDispatchers
import photopher.core.files.DirEntry
import photopher.core.files.EntryKind
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.PathKey
import photopher.core.place.PathKeyPolicy
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.AnalysisResult
import photopher.core.ports.AnalyzerReadiness
import photopher.core.ports.CatalogReader
import photopher.core.ports.CatalogWriter
import photopher.core.ports.DecodeResult
import photopher.core.ports.DecodeRoute
import photopher.core.ports.FileSystemPort
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.ImageDecoder
import photopher.core.ports.ImageRecord
import photopher.core.ports.MetadataReader
import photopher.core.ports.MetadataResult
import photopher.core.ports.PhotoAnalyzer
import photopher.core.ports.PreviewSource
import photopher.core.ports.RenderResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.SaveResult
import photopher.core.ports.StoredFile
import photopher.core.ports.StoredPreview
import photopher.core.ports.TargetSize
import photopher.core.ports.ThumbResult
import photopher.core.ports.ThumbnailMaker
import photopher.core.ports.ThumbnailStore
import photopher.core.ports.CatalogImage
import photopher.core.ports.CatalogIdentity
import java.nio.file.Path
import java.time.LocalDateTime
import java.util.Collections

/** Content markers the fake readers and decoder react to. */
object Content {
    const val DAMAGED = "DAMAGED"
    const val UNDECODABLE = "UNDECODABLE"
    const val HEIC = "HEIC"
}

/** An in-memory folder tree. Records every read. */
class FakeTree : FileSystemPort {
    private class Node(val kind: EntryKind, var bytes: ByteArray, var modified: Long)

    private val nodes = linkedMapOf<Path, Node>()
    val reads: MutableList<Path> = Collections.synchronizedList(mutableListOf())
    val lists: MutableList<Path> = Collections.synchronizedList(mutableListOf())
    val readThreads: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private val unlistable = mutableSetOf<Path>()
    private val unreadable = mutableSetOf<Path>()
    var onRead: suspend (Path) -> Unit = {}

    fun dir(path: Path): Path = path.also { nodes[it] = Node(EntryKind.DIRECTORY, ByteArray(0), 0) }

    fun link(path: Path): Path = path.also { nodes[it] = Node(EntryKind.LINK, ByteArray(0), 0) }

    fun file(path: Path, content: String = "photo", modified: Long = 1000): Path =
        path.also { nodes[it] = Node(EntryKind.FILE, content.toByteArray(), modified) }

    fun change(path: Path, content: String, modified: Long) {
        nodes.getValue(path).apply { bytes = content.toByteArray(); this.modified = modified }
    }

    fun cannotList(path: Path) { unlistable.add(path) }
    fun cannotRead(path: Path) { unreadable.add(path) }

    private fun entryOf(path: Path, node: Node) =
        DirEntry(path.fileName.toString(), node.kind, node.bytes.size.toLong(), node.modified, hidden = false, system = false)

    override suspend fun list(dir: Path): ListResult {
        lists.add(dir)
        if (dir in unlistable) return ListResult.NotAllowed
        if (nodes[dir]?.kind != EntryKind.DIRECTORY) return ListResult.Absent
        return ListResult.Listed(nodes.filterKeys { it.parent == dir }.map { (path, node) -> entryOf(path, node) })
    }

    override suspend fun attributes(path: Path): FileResult<DirEntry> =
        nodes[path]?.let { FileResult.Ok(entryOf(path, it)) } ?: FileResult.Absent

    override suspend fun read(path: Path): FileResult<ByteArray> {
        readThreads.add(Thread.currentThread().name)
        reads.add(path)
        onRead(path)
        if (path in unreadable) return FileResult.NotAllowed
        return nodes[path]?.let { FileResult.Ok(it.bytes.copyOf()) } ?: FileResult.Absent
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
        return MetadataResult.Read(format, PhotoDetails(LocalDateTime.of(2020, 1, 1, 0, 0), Camera("M", "N"), Orientation.NORMAL, null))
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
    class Row(val id: PhotoId, var record: ImageRecord, val folder: String, val name: String)

    private val rows = linkedMapOf<Pair<String, String>, Row>()
    private var nextId = 1L
    val batches: MutableList<List<ImageAtLocation>> = Collections.synchronizedList(mutableListOf())
    val queriedFolders: MutableList<String> = Collections.synchronizedList(mutableListOf())
    var diskFull = false
    /** Runs at the start of each batch write, before anything is committed. */
    var beforeCommit: suspend (batchNumber: Int) -> Unit = {}
    /** Runs after a batch is committed. */
    var afterCommit: suspend (batchNumber: Int) -> Unit = {}

    fun allRows(): List<Row> = rows.values.toList()
    fun rowOf(folder: String, name: String): Row? = rows[pathKeys.keyOf(folder).value to pathKeys.keyOf(name).value]

    override suspend fun putImageAt(location: photopher.core.place.ImageLocation, record: ImageRecord): SaveResult<PhotoId> = error("unused")

    override suspend fun putImagesAt(items: List<ImageAtLocation>): SaveResult<List<PhotoId>> {
        yield()
        val number = batches.size + 1
        beforeCommit(number)
        yield()
        if (diskFull) return SaveResult.DiskFull
        batches.add(items)
        val ids = items.map { item ->
            val key = pathKeys.keyOf(item.location.folderPath).value to pathKeys.keyOf(item.location.fileName).value
            val existing = rows[key]
            if (existing != null) {
                existing.record = item.record
                existing.id
            } else {
                PhotoId(nextId++).also { rows[key] = Row(it, item.record, item.location.folderPath, item.location.fileName) }
            }
        }
        afterCommit(number)
        return SaveResult.Ok(ids)
    }

    override suspend fun image(id: PhotoId): CatalogImage? = null

    override suspend fun storedFilesIn(drive: DriveIdentity, folderPath: String): List<StoredFile> {
        queriedFolders.add(folderPath)
        val folderKey = pathKeys.keyOf(folderPath).value
        return rows.filterKeys { it.first == folderKey }.values.map { StoredFile(it.id, PathKey(pathKeys.keyOf(it.name).value), it.record.fingerprint) }
    }
}

class FakePreviews : ThumbnailStore {
    val stored = linkedMapOf<PhotoId, StoredPreview>()
    val batches: MutableList<List<StoredPreview>> = Collections.synchronizedList(mutableListOf())
    val queries: MutableList<Collection<PhotoId>> = Collections.synchronizedList(mutableListOf())
    var diskFull = false
    var beforeCommit: suspend (batchNumber: Int) -> Unit = {}
    var afterCommit: suspend (batchNumber: Int) -> Unit = {}

    override suspend fun put(preview: StoredPreview): SaveResult<Unit> = error("unused")
    override suspend fun get(id: PhotoId): StoredPreview? = stored[id]

    override suspend fun putAll(previews: List<StoredPreview>): SaveResult<Unit> {
        yield()
        val number = batches.size + 1
        beforeCommit(number)
        yield()
        if (diskFull) return SaveResult.DiskFull
        batches.add(previews)
        previews.forEach { stored[it.photoId] = it }
        afterCommit(number)
        return SaveResult.Ok(Unit)
    }

    override suspend fun previewFingerprints(ids: Collection<PhotoId>): Map<PhotoId, Fingerprint> {
        queries.add(ids.toList())
        return ids.mapNotNull { id -> stored[id]?.let { id to it.fingerprint } }.toMap()
    }
}

fun dispatchersOf(one: CoroutineDispatcher) = AppDispatchers(one, one, one, one)
