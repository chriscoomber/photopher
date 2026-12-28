package photopher.app

import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import org.junit.jupiter.api.Assumptions.assumeTrue
import photopher.core.concurrency.AppDispatchers
import photopher.core.files.DirEntry
import photopher.core.files.FileResult
import photopher.core.files.ListResult
import photopher.core.place.PlaceList
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.FileSystemPort
import photopher.core.ports.DriveDetails
import photopher.core.ports.LockProgress
import photopher.core.ports.SaveResult
import photopher.core.tracking.NameRules
import photopher.core.tracking.NewTrackedFolder
import photopher.core.work.JobResult
import photopher.core.work.LockJob
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.previews.ThumbStore
import photopher.media.heif.HeifLoadResult
import photopher.media.heif.LibheifLoader
import photopher.platform.OsFamily
import photopher.platform.PlatformPorts
import photopher.platform.files.PlatformFiles
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertIs

/** The guarded port with a record of every call that reached it, and how many were refused. */
internal class RecordingFiles(private val inner: FileSystemPort) : FileSystemPort {
    val listed = ConcurrentLinkedQueue<Path>()
    val read = ConcurrentLinkedQueue<Path>()
    val attributesAsked = ConcurrentLinkedQueue<Path>()
    private val refusals = AtomicInteger()

    /** How many list or read calls the guard answered with Refused. */
    val refused: Int get() = refusals.get()

    override suspend fun list(dir: Path): ListResult {
        listed.add(dir)
        return inner.list(dir).also { if (it == ListResult.Refused) refusals.incrementAndGet() }
    }

    override suspend fun attributes(path: Path): FileResult<DirEntry> {
        attributesAsked.add(path)
        return inner.attributes(path)
    }

    override suspend fun read(path: Path): FileResult<ByteArray> {
        read.add(path)
        return inner.read(path).also { if (it == FileResult.Refused) refusals.incrementAndGet() }
    }
}

/** One row of the catalog's skipped-item table, read straight from the file. */
internal data class SkippedRow(val path: String, val kind: String, val reason: String)

/**
 * The scan as the app wires it, over real stores in a temp folder and the real Windows file and drive ports
 * behind a guard that allows only [allowedPlaces]. A path in [onlineOnly] counts as stored only online. Closing it
 * closes the stores.
 */
internal class ScanRig(private val appData: Path, allowedPlaces: List<Path>) : AutoCloseable {
    val onlineOnly: MutableSet<Path> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    val dispatchers: AppDispatchers = ProductionDispatchers.create()
    private val parts: RootParts = openParts(appData, dispatchers)
    val files = RecordingFiles(PlatformFiles.forOs(OsFamily.WINDOWS, dispatchers.io, PlaceList(allowedPlaces, UpperCaseUtf16PathKeys)) { path, _, _ -> path in onlineOnly })
    val drives = PlatformPorts.drives(OsFamily.WINDOWS, dispatchers.io)
    val assembly: ScanAssembly = ScanWiring.build(
        parts, files, drives, EditionFeatures(emptyList()), UpperCaseUtf16PathKeys, dispatchers, ProductionDispatchers.workerCounts(),
    )
    val catalog: CatalogDb get() = parts.catalog
    val previews: ThumbStore get() = parts.previews

    /** Records [root] as a tracked folder on its real drive, as Welcome would. */
    fun track(root: Path, name: String = root.fileName.toString(), reachedByOuter: Boolean = false): TrackedFolderId = runBlocking {
        val drive: DriveDetails = checkNotNull(drives.driveAt(root)) { "no drive for $root" }
        val saved = catalog.addTrackedFolders(
            listOf(NewTrackedFolder(drive, root.toString(), name, NameRules.nameKey(name), reachedByOuter, 0L)),
            completingWelcome = false,
        )
        assertIs<SaveResult.Ok<List<TrackedFolderId>>>(saved).value.single()
    }

    /** Runs a first scan of [ids] as the work queue would and returns what it finished with. */
    fun firstScan(ids: List<TrackedFolderId>, progress: LockProgress = LockProgress { _, _ -> }): JobResult.Done = runBlocking {
        assertIs<JobResult.Done>(assembly.scanner.run(LockJob.FirstScan(ids), progress))
    }

    fun firstScan(id: TrackedFolderId, progress: LockProgress = LockProgress { _, _ -> }): JobResult.Done = firstScan(listOf(id), progress)

    /** Runs the startup check over every tracked folder as the work queue would and returns what it finished with. */
    fun startupCheck(progress: LockProgress = LockProgress { _, _ -> }): JobResult.Done = runBlocking {
        assertIs<JobResult.Done>(assembly.scanner.run(LockJob.StartupCheck, progress))
    }

    fun photoCount(): Int = runBlocking { catalog.loadLibrary().photos.size }

    /** Every skipped item the scan recorded, in the order of their paths. */
    fun skippedItems(): List<SkippedRow> = DriverManager.getConnection("jdbc:sqlite:${appData.resolve("catalog.db")}").use { connection ->
        connection.createStatement().use { statement ->
            statement.executeQuery("SELECT path, kind, reason FROM skipped_item ORDER BY path").use { rows ->
                buildList { while (rows.next()) add(SkippedRow(rows.getString(1), rows.getString(2), rows.getString(3))) }
            }
        }
    }

    override fun close() = parts.close()

    companion object {
        /** Opens the stores and libheif the way the app does, in [appData]. */
        fun openParts(appData: Path, dispatchers: AppDispatchers): RootParts {
            val nativeDir = Path.of(requireNotNull(System.getProperty("photopher.nativeDir")))
            Files.createDirectories(appData)
            val catalog = (CatalogDb.open(appData.resolve("catalog.db"), UpperCaseUtf16PathKeys, dispatchers) as StoreOpenResult.Opened).store
            val previews = (ThumbStore.open(appData.resolve("previews.db"), catalog.identity, dispatchers) as StoreOpenResult.Opened).store
            val heic = assertIs<HeifLoadResult.Loaded>(LibheifLoader().load(nativeDir)).decoder
            return RootParts(catalog, previews, heic)
        }
    }
}

/** A solid-colour picture written to [path] (parents made), so a scan finds a real photo. */
internal fun writePicture(path: Path, width: Int = 320, height: Int = 240, format: EncodedImageFormat = EncodedImageFormat.JPEG, colour: Int = 0xFF3070C0.toInt()) {
    Files.createDirectories(path.parent)
    Surface.makeRasterN32Premul(width, height).use { surface ->
        surface.canvas.clear(colour)
        surface.makeImageSnapshot().use { Files.write(path, checkNotNull(it.encodeToData(format, 90)).bytes) }
    }
}

/** [jpeg] with the TIFF block [tiff] in an EXIF segment, put right after the file's two-byte start. */
internal fun jpegWithExif(jpeg: ByteArray, tiff: ByteArray): ByteArray {
    val header = "Exif".toByteArray() + byteArrayOf(0, 0)
    val length = 2 + header.size + tiff.size
    val segment = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (length shr 8).toByte(), length.toByte()) + header + tiff
    return jpeg.copyOfRange(0, 2) + segment + jpeg.copyOfRange(2, jpeg.size)
}

/** A solid-colour JPEG at [path] that records when it was [takenAt] ("2024:01:02 10:15:30") and no camera. */
internal fun writeDatedPicture(path: Path, takenAt: String, width: Int, height: Int) {
    writePicture(path, width, height)
    // The main directory holds only the pointer (0x8769) to the Exif one at 26, which holds the date (0x9003), kept at 44.
    val tiff = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN)
        .put("II".toByteArray()).putShort(42).putInt(8)
        .putShort(1).putShort(0x8769.toShort()).putShort(4).putInt(1).putInt(26).putInt(0)
        .putShort(1).putShort(0x9003.toShort()).putShort(2).putInt(20).putInt(44).putInt(0)
        .put(takenAt.toByteArray()).array()
    Files.write(path, jpegWithExif(Files.readAllBytes(path), tiff))
}

/** Runs a Windows tool and returns its exit code and output. */
private fun runTool(vararg command: String): Pair<Int, String> {
    val process = ProcessBuilder(*command).redirectErrorStream(true).start()
    val output = process.inputStream.readAllBytes().toString(Charsets.UTF_8).trim()
    return process.waitFor() to output
}

/** Makes a junction at [link] to [target]. */
internal fun makeJunction(link: Path, target: Path) {
    val (code, output) = runTool("cmd", "/c", "mklink", "/J", link.toString(), target.toString())
    check(code == 0) { "mklink /J failed ($code): $output" }
}

/** Denies the current user [permission] on [path] while [body] runs, then removes the denial; skips naming the tool's answer when it is refused. */
internal fun <T> withDenied(path: Path, permission: String, body: () -> T): T {
    val user = System.getProperty("user.name")
    val (code, output) = runTool("icacls", path.toString(), "/deny", "$user:($permission)")
    assumeTrue(code == 0, "icacls could not change the permissions of the test folder (exit $code): $output")
    try {
        return body()
    } finally {
        runTool("icacls", path.toString(), "/remove:d", user)
    }
}

/** Test-only kernel32 call: gives an existing file a reparse tag that no filter handles (see [setReparseTag]). */
internal object ReparseTags {
    private val linker = Linker.nativeLinker()
    private val lookup = SymbolLookup.libraryLookup("kernel32", Arena.global())
    private val capture = Linker.Option.captureCallState("GetLastError")
    private val errorOffset = Linker.Option.captureStateLayout().byteOffset(MemoryLayout.PathElement.groupElement("GetLastError"))
    private val createFile = linker.downcallHandle(
        lookup.find("CreateFileW").get(),
        FunctionDescriptor.of(
            ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
            ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
        ),
        capture,
    )
    private val closeHandle = linker.downcallHandle(lookup.find("CloseHandle").get(), FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS))
    private val deviceIoControl = linker.downcallHandle(
        lookup.find("DeviceIoControl").get(),
        FunctionDescriptor.of(
            ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
            ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
        ),
        capture,
    )

    /** An unregistered third-party tag (high bit set): NTFS accepts it and no filter driver handles it. */
    const val THIRD_PARTY_TAG: Int = 0x8000F001.toInt()

    /** Gives the file at [path] the reparse tag [tag]. Returns null on success, or the Windows error code that refused it. */
    fun setReparseTag(path: Path, tag: Int = THIRD_PARTY_TAG): Int? {
        Arena.ofConfined().use { arena ->
            val state = arena.allocate(Linker.Option.captureStateLayout())
            val name = arena.allocateFrom("\\\\?\\" + path, StandardCharsets.UTF_16LE)
            // GENERIC_WRITE, no sharing, OPEN_EXISTING, OPEN_REPARSE_POINT | BACKUP_SEMANTICS
            val handle = createFile.invoke(state, name, 0x40000000, 0, MemorySegment.NULL, 3, 0x00200000 or 0x02000000, MemorySegment.NULL) as MemorySegment
            if (handle.address() == -1L) return state.get(ValueLayout.JAVA_INT, errorOffset)
            try {
                val buffer = arena.allocate(24)
                buffer.set(ValueLayout.JAVA_INT, 0, tag)
                buffer.set(ValueLayout.JAVA_SHORT, 4, 16)
                for (i in 8 until 24) buffer.set(ValueLayout.JAVA_BYTE, i.toLong(), (0x40 + i).toByte())
                val returned = arena.allocate(4)
                val ok = deviceIoControl.invoke(state, handle, 0x000900A4, buffer, 24, MemorySegment.NULL, 0, returned, MemorySegment.NULL) as Int
                return if (ok != 0) null else state.get(ValueLayout.JAVA_INT, errorOffset)
            } finally {
                closeHandle.invoke(handle) as Int
            }
        }
    }
}

/** Known folders that are exactly the ones given. */
internal class FixedKnownFolders(private val folders: List<photopher.core.ports.KnownFolder>) : photopher.core.ports.KnownFolders {
    override suspend fun suggested(): List<photopher.core.ports.KnownFolder> = folders
    override suspend fun syncRoots(): List<Path> = emptyList()
    override suspend fun pictures(): Path? = folders.firstOrNull()?.path
}
