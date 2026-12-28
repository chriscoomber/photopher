package photopher.data.catalog

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.AppState
import photopher.core.library.ChangeSet
import photopher.core.library.FolderNode
import photopher.core.library.LibraryContents
import photopher.core.library.TrackedFolder
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.PathKey
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.DriveDetails
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.SaveResult
import photopher.core.scan.SkipReason
import photopher.core.scan.SkippedItem
import photopher.core.scan.SkippedKind
import photopher.core.tracking.NameRules
import photopher.core.tracking.NewTrackedFolder
import photopher.data.Replacement
import photopher.data.StoreOpenResult
import photopher.data.location
import photopher.data.opened
import photopher.data.realDispatchers
import photopher.data.record
import java.nio.file.Path
import java.sql.DriverManager
import java.time.LocalDateTime
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The catalog's first-run writes, reads and change sets, against a real SQLite file in a temp folder. */
class CatalogDbFirstRunTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("catalog.db")
    private val drive = DriveIdentity("drive-1")
    private val fotos = "C:\\Fotos"

    private fun open(extra: Map<String, String> = emptyMap()) =
        CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers, extra).opened()

    private fun <T> withConnection(body: (java.sql.Connection) -> T): T =
        DriverManager.getConnection("jdbc:sqlite:$file").use(body)

    /** The first column of each row a SELECT gives. */
    private fun select(statement: String): List<String?> = withConnection { connection ->
        val rows = mutableListOf<String?>()
        connection.createStatement().executeQuery(statement).use { while (it.next()) rows += it.getString(1) }
        rows
    }

    private fun update(statement: String) = withConnection { it.createStatement().executeUpdate(statement) }

    /**
     * Closes [catalog] and opens the same file again with room for only [headroomPages] more pages, so a
     * big enough write runs out of space. Measured after closing so the schema and old rows always fit.
     */
    private fun reopenTight(catalog: CatalogDb, headroomPages: Int = 6): CatalogDb {
        catalog.close()
        val pages = select("PRAGMA page_count").single()!!.toLong()
        return open(mapOf("max_page_count" to (pages + headroomPages).toString()))
    }

    private fun folder(
        name: String,
        path: String,
        label: String? = "Photos",
        driveIdentity: DriveIdentity = drive,
        reachedByOuter: Boolean = false,
        addedAtMillis: Long = 1_000L,
    ) = NewTrackedFolder(DriveDetails(driveIdentity, label), path, name, NameRules.nameKey(name), reachedByOuter, addedAtMillis)

    private fun bigFolders(count: Int = 300) =
        (1..count).map { folder("name$it" + "y".repeat(1500), "C:\\Big$it" + "x".repeat(1500)) }

    private fun okIds(result: SaveResult<List<TrackedFolderId>>) = assertIs<SaveResult.Ok<List<TrackedFolderId>>>(result).value

    private fun photoIds(result: SaveResult<List<PhotoId>>) = assertIs<SaveResult.Ok<List<PhotoId>>>(result).value

    private fun at(folderPath: String, vararg names: String, size: Long = 1) =
        names.map { ImageAtLocation(location(it, folderPath), record(size = size)) }

    private fun skipped(path: String, kind: SkippedKind = SkippedKind.FILE, reason: SkipReason = SkipReason.DAMAGED) =
        SkippedItem(drive, path, kind, reason)

    /** Change sets collected from a subscription that is live before the first write. */
    private class Collected(val sets: CopyOnWriteArrayList<ChangeSet>, val job: Job) {
        suspend fun awaitCount(count: Int) = withTimeout(10_000) { while (sets.size < count) delay(10) }
    }

    private suspend fun CoroutineScope.collecting(catalog: CatalogDb, onEach: (ChangeSet) -> Unit = {}): Collected {
        val sets = CopyOnWriteArrayList<ChangeSet>()
        val subscribed = CompletableDeferred<Unit>()
        val job = launch(Dispatchers.Default) {
            catalog.changes.onSubscription { subscribed.complete(Unit) }.collect {
                onEach(it)
                sets += it
            }
        }
        subscribed.await()
        return Collected(sets, job)
    }

    // ---- Welcome and tracked folders ----

    @Test
    fun `a new catalog has Welcome not completed and has not started again`() = runBlocking<Unit> {
        val catalog = open()
        assertEquals(AppState(welcomeCompleted = false, startedAgain = false), catalog.appState())
        catalog.close()
    }

    @Test
    fun `completing Welcome sets it and clears started again`() = runBlocking<Unit> {
        val catalog = open()
        update("UPDATE app_state SET started_again = 1")
        assertEquals(SaveResult.Ok(Unit), catalog.completeWelcome())
        assertEquals(AppState(welcomeCompleted = true, startedAgain = false), catalog.appState())
        catalog.close()
    }

    @Test
    fun `adding tracked folders writes drives, labels, folders and the Welcome flag in one transaction`() = runBlocking<Unit> {
        val catalog = open()
        val sets = collecting(catalog)
        okIds(catalog.addTrackedFolders(listOf(folder("Pictures", "C:\\Pictures"), folder("Desktop", "C:\\Desktop")), completingWelcome = true))
        sets.awaitCount(1)
        delay(200)

        assertEquals(listOf("1"), select("SELECT COUNT(*) FROM drive"))
        assertEquals(listOf("Photos"), select("SELECT label FROM drive"))
        assertEquals(listOf("Pictures", "Desktop"), select("SELECT name FROM tracked_folder ORDER BY id"))
        assertEquals(listOf("USER", "USER"), select("SELECT kind FROM tracked_folder ORDER BY id"))
        assertEquals(AppState(welcomeCompleted = true, startedAgain = false), catalog.appState())
        assertEquals(1, sets.sets.size)
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `adding tracked folders without the Welcome flag leaves Welcome not completed`() = runBlocking<Unit> {
        val catalog = open()
        okIds(catalog.addTrackedFolders(listOf(folder("Pictures", "C:\\Pictures")), completingWelcome = false))
        assertEquals(AppState(welcomeCompleted = false, startedAgain = false), catalog.appState())
        catalog.close()
    }

    @Test
    fun `adding tracked folders returns their IDs in order`() = runBlocking<Unit> {
        val catalog = open()
        val ids = okIds(catalog.addTrackedFolders(listOf(folder("Zebra", "C:\\Z"), folder("Apple", "C:\\A")), completingWelcome = false))
        assertEquals(2, ids.toSet().size)
        assertEquals(ids, catalog.trackedFolders().map { it.id })
        assertEquals(listOf("Zebra", "Apple"), catalog.trackedFolders().map { it.name })
        catalog.close()
    }

    @Test
    fun `a full disk when adding tracked folders changes nothing`() = runBlocking<Unit> {
        val catalog = reopenTight(open())
        assertEquals(SaveResult.DiskFull, catalog.addTrackedFolders(bigFolders(), completingWelcome = true))
        assertEquals(listOf("0"), select("SELECT COUNT(*) FROM tracked_folder"))
        assertEquals(listOf("0"), select("SELECT COUNT(*) FROM drive"))
        assertEquals(AppState(welcomeCompleted = false, startedAgain = false), catalog.appState())
        catalog.close()
    }

    @Test
    fun `adding a folder on a known drive refreshes its label`() = runBlocking<Unit> {
        val catalog = open()
        okIds(catalog.addTrackedFolders(listOf(folder("First", "C:\\First", label = "Old name")), completingWelcome = false))
        okIds(catalog.addTrackedFolders(listOf(folder("Second", "C:\\Second", label = "New name")), completingWelcome = false))
        assertEquals(listOf("1"), select("SELECT COUNT(*) FROM drive"))
        assertEquals(listOf("New name"), select("SELECT label FROM drive"))
        catalog.close()
    }

    @Test
    fun `a second folder with the same name key is refused`() = runBlocking<Unit> {
        val catalog = open()
        okIds(catalog.addTrackedFolders(listOf(folder("Photos", "C:\\One")), completingWelcome = false))
        assertFails { catalog.addTrackedFolders(listOf(folder("PHOTOS", "C:\\Two")), completingWelcome = false) }
        assertEquals(listOf("1"), select("SELECT COUNT(*) FROM tracked_folder"))
        catalog.close()
    }

    // ---- Folder chains and photos ----

    @Test
    fun `writing images creates every folder from the tracked folder down with parent links`() = runBlocking<Unit> {
        val catalog = open()
        photoIds(catalog.putImagesAt(fotos, at("$fotos\\2020\\Trip", "a.jpg")))

        val folders = catalog.loadLibrary().folders.sortedBy { it.path }
        assertEquals(listOf(fotos, "$fotos\\2020", "$fotos\\2020\\Trip"), folders.map { it.path })
        assertNull(folders[0].parent)
        assertEquals(folders[0].id, folders[1].parent)
        assertEquals(folders[1].id, folders[2].parent)
        catalog.close()
    }

    @Test
    fun `writing no images writes nothing and emits nothing`() = runBlocking<Unit> {
        val catalog = open()
        val sets = collecting(catalog)

        assertEquals(emptyList(), photoIds(catalog.putImagesAt(fotos, emptyList())))
        delay(300)

        assertEquals(listOf("0"), select("SELECT COUNT(*) FROM folder"))
        assertEquals(listOf("0"), select("SELECT COUNT(*) FROM image_file"))
        assertEquals(emptyList(), sets.sets.toList())
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `writing images in a folder outside the start of the chain is refused as a programming error`() = runBlocking<Unit> {
        val catalog = open()
        assertFailsWith<IllegalArgumentException> { catalog.putImagesAt(fotos, at("C:\\Other", "a.jpg")) }
        assertEquals(listOf("0"), select("SELECT COUNT(*) FROM image_file"))
        assertEquals(listOf("0"), select("SELECT COUNT(*) FROM folder"))
        catalog.close()
    }

    @Test
    fun `writing images in a folder that only starts like the start of the chain is refused`() = runBlocking<Unit> {
        val catalog = open()
        assertFailsWith<IllegalArgumentException> { catalog.putImagesAt(fotos, at("${fotos}X", "a.jpg")) }
        assertEquals(listOf("0"), select("SELECT COUNT(*) FROM image_file"))
        catalog.close()
    }

    @Test
    fun `the tracked folder's row links to its parent's row when that row exists`() = runBlocking<Unit> {
        val catalog = open()
        photoIds(catalog.putImagesAt(fotos, at(fotos, "outer.jpg")))
        photoIds(catalog.putImagesAt("$fotos\\Sub", at("$fotos\\Sub", "inner.jpg")))

        val folders = catalog.loadLibrary().folders.associateBy { it.path }
        assertEquals(folders.getValue(fotos).id, folders.getValue("$fotos\\Sub").parent)
        catalog.close()
    }

    @Test
    fun `an inner tracked folder's row is linked when an outer walk writes its parent`() = runBlocking<Unit> {
        val catalog = open()
        photoIds(catalog.putImagesAt("$fotos\\Sub", at("$fotos\\Sub", "inner.jpg")))
        assertNull(catalog.loadLibrary().folders.single().parent)

        photoIds(catalog.putImagesAt(fotos, at("$fotos\\Sub", "inner.jpg", "other.jpg")))

        val folders = catalog.loadLibrary().folders.associateBy { it.path }
        assertEquals(folders.getValue(fotos).id, folders.getValue("$fotos\\Sub").parent)
        catalog.close()
    }

    @Test
    fun `loading the library gives each photo its file name key`() = runBlocking<Unit> {
        val catalog = open()
        val ids = photoIds(catalog.putImagesAt(fotos, at(fotos, "p1.jpg", "Second.JPG")))

        val photos = catalog.loadLibrary().photos.associateBy { it.id }
        assertEquals(PathKey("P1.JPG"), photos.getValue(ids[0]).nameKey)
        assertEquals(PathKey("SECOND.JPG"), photos.getValue(ids[1]).nameKey)
        assertEquals(LocalDateTime.of(2021, 6, 15, 14, 30, 0), photos.getValue(ids[0]).takenAt)
        catalog.close()
    }

    @Test
    fun `a photo's camera is in the change set that adds it and in the loaded library, as recorded`() = runBlocking<Unit> {
        val cameras = listOf(Camera("Canon", "Canon EOS 450D"), Camera("Canon", null), Camera(null, "EOS"), Camera.NOT_RECORDED)
        val catalog = open()
        val added = async(start = CoroutineStart.UNDISPATCHED) { catalog.changes.first() }
        val items = cameras.mapIndexed { i, camera -> ImageAtLocation(location("p$i.jpg", fotos), record(camera = camera)) }
        val ids = photoIds(catalog.putImagesAt(fotos, items))

        assertEquals(cameras, added.await().photosAdded.map { it.camera })
        val loaded = catalog.loadLibrary().photos.associateBy { it.id }
        assertEquals(cameras, ids.map { loaded.getValue(it).camera })
        catalog.close()
    }

    @Test
    fun `loading the library gives present photos only`() = runBlocking<Unit> {
        val catalog = open()
        val ids = photoIds(catalog.putImagesAt(fotos, at(fotos, "here.jpg", "gone.jpg")))
        update("UPDATE image_file SET presence = 'MISSING' WHERE id = ${ids[1].value}")

        assertEquals(listOf(ids[0]), catalog.loadLibrary().photos.map { it.id })
        catalog.close()
    }

    @Test
    fun `loading the library leaves out images whose verdict is not photo`() = runBlocking<Unit> {
        val catalog = open()
        val items = listOf(
            ImageAtLocation(location("photo.jpg", fotos), record()),
            ImageAtLocation(location("left-out.jpg", fotos), record().copy(autoVerdict = Verdict.LEFT_OUT)),
            ImageAtLocation(location("user-says-no.jpg", fotos), record()),
            ImageAtLocation(location("user-says-yes.jpg", fotos), record().copy(autoVerdict = Verdict.LEFT_OUT)),
        )
        val ids = photoIds(catalog.putImagesAt(fotos, items))
        update("UPDATE image_file SET user_verdict = 'NOT_PHOTO' WHERE id = ${ids[2].value}")
        update("UPDATE image_file SET user_verdict = 'PHOTO' WHERE id = ${ids[3].value}")

        assertEquals(setOf(ids[0], ids[3]), catalog.loadLibrary().photos.map { it.id }.toSet())
        catalog.close()
    }

    @Test
    fun `loading the library gives folders with their drives and tracked folders by ID`() = runBlocking<Unit> {
        val catalog = open()
        val ids = okIds(
            catalog.addTrackedFolders(
                listOf(folder("Zebra", "C:\\Z"), folder("Apple", "D:\\A", driveIdentity = DriveIdentity("drive-2"), reachedByOuter = true)),
                completingWelcome = false,
            ),
        )
        photoIds(catalog.putImagesAt("C:\\Z", at("C:\\Z", "a.jpg")))

        val library: LibraryContents = catalog.loadLibrary()
        assertEquals(
            listOf(
                TrackedFolder(ids[0], drive, "C:\\Z", PathKey("C:\\Z"), "Zebra", reachedByOuter = false),
                TrackedFolder(ids[1], DriveIdentity("drive-2"), "D:\\A", PathKey("D:\\A"), "Apple", reachedByOuter = true),
            ),
            library.trackedFolders,
        )
        val node: FolderNode = library.folders.single()
        assertEquals(drive, node.drive)
        assertEquals("C:\\Z", node.path)
        assertEquals(PathKey("C:\\Z"), node.pathKey)
        assertEquals(listOf(node.id), library.photos.map { it.folder })
        catalog.close()
    }

    // ---- Skipped items ----

    @Test
    fun `replacing skipped items replaces only those under the folder`() = runBlocking<Unit> {
        val catalog = open()
        val old = listOf(skipped("$fotos\\old.jpg"), skipped("$fotos\\Sub\\older.jpg"), skipped("C:\\Other\\keep.jpg"))
        assertEquals(SaveResult.Ok(Unit), catalog.replaceSkippedItems(drive, fotos, emptyList(), old, 1L))

        assertEquals(SaveResult.Ok(Unit), catalog.replaceSkippedItems(drive, fotos, emptyList(), listOf(skipped("$fotos\\new.jpg")), 2L))

        assertEquals(listOf("$fotos\\new.jpg", "C:\\Other\\keep.jpg"), select("SELECT path FROM skipped_item ORDER BY path"))
        catalog.close()
    }

    @Test
    fun `replacing skipped items leaves a folder that only starts like the folder`() = runBlocking<Unit> {
        val catalog = open()
        catalog.replaceSkippedItems(drive, "${fotos}X", emptyList(), listOf(skipped("${fotos}X\\keep.jpg")), 1L)

        catalog.replaceSkippedItems(drive, fotos, emptyList(), emptyList(), 2L)

        assertEquals(listOf("${fotos}X\\keep.jpg"), select("SELECT path FROM skipped_item"))
        catalog.close()
    }

    @Test
    fun `replacing skipped items matches the folder whatever its capitals`() = runBlocking<Unit> {
        val catalog = open()
        catalog.replaceSkippedItems(drive, fotos, emptyList(), listOf(skipped("$fotos\\old.jpg")), 1L)

        catalog.replaceSkippedItems(drive, "c:\\FOTOS", emptyList(), emptyList(), 2L)

        assertEquals(listOf("0"), select("SELECT COUNT(*) FROM skipped_item"))
        catalog.close()
    }

    @Test
    fun `replacing skipped items keeps those under the excepted folders`() = runBlocking<Unit> {
        val catalog = open()
        val old = listOf(skipped("$fotos\\Outer.jpg"), skipped("$fotos\\Inner\\Deep\\kept.jpg"), skipped("$fotos\\Inner\\kept2.jpg"))
        catalog.replaceSkippedItems(drive, fotos, emptyList(), old, 1L)

        catalog.replaceSkippedItems(drive, fotos, listOf("$fotos\\Inner"), emptyList(), 2L)

        assertEquals(
            listOf("$fotos\\Inner\\Deep\\kept.jpg", "$fotos\\Inner\\kept2.jpg"),
            select("SELECT path FROM skipped_item ORDER BY path"),
        )
        catalog.close()
    }

    @Test
    fun `replacing skipped items stores each item's kind, reason and the time it was found`() = runBlocking<Unit> {
        val catalog = open()
        val items = listOf(skipped("$fotos\\Locked", SkippedKind.FOLDER, SkipReason.NOT_ALLOWED), skipped("$fotos\\bad.jpg"))

        catalog.replaceSkippedItems(drive, fotos, emptyList(), items, 12_345L)

        assertEquals(
            listOf("FILE/DAMAGED/12345", "FOLDER/NOT_ALLOWED/12345"),
            select("SELECT kind || '/' || reason || '/' || found_at FROM skipped_item ORDER BY kind"),
        )
        catalog.close()
    }

    @Test
    fun `replacing skipped items on a drive not seen before adds the drive`() = runBlocking<Unit> {
        val catalog = open()
        catalog.replaceSkippedItems(DriveIdentity("new-drive"), "E:\\", emptyList(), listOf(SkippedItem(DriveIdentity("new-drive"), "E:\\x.jpg", SkippedKind.FILE, SkipReason.DAMAGED)), 1L)

        assertEquals(listOf("new-drive"), select("SELECT identity FROM drive"))
        assertEquals(listOf("1"), select("SELECT COUNT(*) FROM skipped_item"))
        catalog.close()
    }

    @Test
    fun `a full disk when replacing skipped items keeps the old ones`() = runBlocking<Unit> {
        val first = open()
        first.replaceSkippedItems(drive, fotos, emptyList(), listOf(skipped("$fotos\\old.jpg")), 1L)
        val catalog = reopenTight(first)
        val tooMany = (1..300).map { skipped("$fotos\\" + "z".repeat(1500) + it) }

        assertEquals(SaveResult.DiskFull, catalog.replaceSkippedItems(drive, fotos, emptyList(), tooMany, 2L))

        assertEquals(listOf("$fotos\\old.jpg"), select("SELECT path FROM skipped_item"))
        catalog.close()
    }

    // ---- Change sets ----

    @Test
    fun `each committed transaction emits one change set after the commit`() = runBlocking<Unit> {
        val catalog = open()
        val rowsSeenAtEmit = CopyOnWriteArrayList<String?>()
        val sets = collecting(catalog) { rowsSeenAtEmit += select("SELECT COUNT(*) FROM image_file").single() }

        photoIds(catalog.putImagesAt(fotos, at(fotos, "a.jpg", "b.jpg", "c.jpg")))
        sets.awaitCount(1)
        okIds(catalog.addTrackedFolders(listOf(folder("Pictures", "C:\\Pictures")), completingWelcome = false))
        sets.awaitCount(2)
        delay(200)

        assertEquals(2, sets.sets.size)
        assertEquals("3", rowsSeenAtEmit.first())
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `a change set carries the summaries of added and changed photos`() = runBlocking<Unit> {
        val catalog = open()
        val sets = collecting(catalog)

        val ids = photoIds(catalog.putImagesAt(fotos, at(fotos, "a.jpg", "b.jpg")))
        photoIds(catalog.putImagesAt(fotos, at(fotos, "a.jpg", "b.jpg", size = 2)))
        sets.awaitCount(2)

        val added = sets.sets[0]
        assertEquals(ids, added.photosAdded.map { it.id })
        assertEquals(listOf(PathKey("A.JPG"), PathKey("B.JPG")), added.photosAdded.map { it.nameKey })
        assertEquals(LocalDateTime.of(2021, 6, 15, 14, 30, 0), added.photosAdded.first().takenAt)
        assertEquals(emptyList(), added.photosChanged)
        val changed = sets.sets[1]
        assertEquals(ids, changed.photosChanged.map { it.id })
        assertEquals(emptyList(), changed.photosAdded)
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `a change set carries new folders and changed parent links`() = runBlocking<Unit> {
        val catalog = open()
        val sets = collecting(catalog)

        photoIds(catalog.putImagesAt("$fotos\\Sub", at("$fotos\\Sub", "a.jpg")))
        photoIds(catalog.putImagesAt(fotos, at("$fotos\\Sub", "a.jpg")))
        sets.awaitCount(2)

        val first = sets.sets[0].foldersPut
        assertEquals(listOf("$fotos\\Sub"), first.map { it.path })
        assertNull(first.single().parent)
        val second = sets.sets[1].foldersPut.associateBy { it.path }
        assertEquals(setOf(fotos, "$fotos\\Sub"), second.keys)
        assertEquals(second.getValue(fotos).id, second.getValue("$fotos\\Sub").parent)
        assertEquals(first.single().id, second.getValue("$fotos\\Sub").id)
        assertEquals(drive, second.getValue(fotos).drive)
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `a change set lists new folders top down in the order the images first reach them`() = runBlocking<Unit> {
        val catalog = open()
        val sets = collecting(catalog)

        // The first image is deep in B, then one is in A, then one in B itself (B is already there by then).
        val items = at("$fotos\\B\\Deep", "first.jpg") + at("$fotos\\A", "second.jpg") + at("$fotos\\B", "third.jpg")
        photoIds(catalog.putImagesAt(fotos, items))
        sets.awaitCount(1)

        val change = sets.sets.single()
        assertEquals(
            listOf(fotos, "$fotos\\B", "$fotos\\B\\Deep", "$fotos\\A"),
            change.foldersPut.map { it.path },
        )
        assertEquals(
            listOf(PathKey("FIRST.JPG"), PathKey("SECOND.JPG"), PathKey("THIRD.JPG")),
            change.photosAdded.map { it.nameKey },
        )
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `a change set lists changed photos in the order of the items`() = runBlocking<Unit> {
        val catalog = open()
        photoIds(catalog.putImagesAt(fotos, at(fotos, "a.jpg", "b.jpg", "c.jpg")))
        val sets = collecting(catalog)

        photoIds(catalog.putImagesAt(fotos, at(fotos, "c.jpg", "a.jpg", "b.jpg", size = 2)))
        sets.awaitCount(1)

        assertEquals(
            listOf(PathKey("C.JPG"), PathKey("A.JPG"), PathKey("B.JPG")),
            sets.sets.single().photosChanged.map { it.nameKey },
        )
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `a change set carries added tracked folders with their names`() = runBlocking<Unit> {
        val catalog = open()
        val sets = collecting(catalog)

        val ids = okIds(catalog.addTrackedFolders(listOf(folder("Pictures", "C:\\Pictures", reachedByOuter = true)), completingWelcome = true))
        sets.awaitCount(1)

        val added = sets.sets.single()
        assertEquals(
            listOf(TrackedFolder(ids.single(), drive, "C:\\Pictures", PathKey("C:\\PICTURES"), "Pictures", reachedByOuter = true)),
            added.trackedFoldersAdded,
        )
        assertEquals(AppState(welcomeCompleted = true, startedAgain = false), added.appState)
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `a change set leaves the app state out when adding folders did not change it`() = runBlocking<Unit> {
        val catalog = open()
        val sets = collecting(catalog)

        okIds(catalog.addTrackedFolders(listOf(folder("Pictures", "C:\\Pictures")), completingWelcome = false))
        sets.awaitCount(1)

        assertNull(sets.sets.single().appState)
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `completing Welcome emits a change set with the app state`() = runBlocking<Unit> {
        val catalog = open()
        val sets = collecting(catalog)

        catalog.completeWelcome()
        sets.awaitCount(1)

        assertEquals(AppState(welcomeCompleted = true, startedAgain = false), sets.sets.single().appState)
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `replacing skipped items emits a change set that says so`() = runBlocking<Unit> {
        val catalog = open()
        val sets = collecting(catalog)

        catalog.replaceSkippedItems(drive, fotos, emptyList(), listOf(skipped("$fotos\\a.jpg")), 1L)
        sets.awaitCount(1)

        assertTrue(sets.sets.single().skippedItemsReplaced)
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `change sets arrive in commit order`() = runBlocking<Unit> {
        val catalog = open()
        val gate = CompletableDeferred<Unit>()
        val received = CopyOnWriteArrayList<ChangeSet>()
        val subscribed = CompletableDeferred<Unit>()
        val collector = launch(Dispatchers.Default) {
            catalog.changes.onSubscription { subscribed.complete(Unit) }.collect {
                gate.await()
                received += it
            }
        }
        subscribed.await()
        // Two writers at once, more writes than the buffer holds, so calls are suspended while they wait to emit.
        val writers = listOf("a", "b").map { prefix ->
            launch(Dispatchers.Default) {
                repeat(40) { photoIds(catalog.putImagesAt(fotos, at(fotos, "$prefix$it.jpg"))) }
            }
        }
        delay(500)
        gate.complete(Unit)
        withTimeout(20_000) { writers.forEach { it.join() } }
        withTimeout(20_000) { while (received.size < 80) delay(10) }

        // Photo IDs are given out as the transactions commit, so rising IDs mean change sets in commit order.
        val ids = received.map { it.photosAdded.single().id.value }
        assertEquals(ids.sorted(), ids)
        assertEquals(80, ids.toSet().size)
        collector.cancel()
        catalog.close()
    }

    @Test
    fun `change sets of writes one after another arrive in the order they were written`() = runBlocking<Unit> {
        val catalog = open()
        val sets = collecting(catalog)

        repeat(20) { photoIds(catalog.putImagesAt(fotos, at(fotos, "p$it.jpg"))) }
        sets.awaitCount(20)

        assertEquals((0 until 20).map { PathKey("P$it.JPG") }, sets.sets.map { it.photosAdded.single().nameKey })
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `a slow collector makes the writing call wait and loses nothing`() = runBlocking<Unit> {
        val catalog = open()
        val gate = CompletableDeferred<Unit>()
        val received = CopyOnWriteArrayList<ChangeSet>()
        val subscribed = CompletableDeferred<Unit>()
        val collector = launch(Dispatchers.Default) {
            catalog.changes.onSubscription { subscribed.complete(Unit) }.collect {
                gate.await()
                received += it
            }
        }
        subscribed.await()
        val written = AtomicInteger()
        val writer = launch {
            repeat(100) {
                photoIds(catalog.putImagesAt(fotos, at(fotos, "p$it.jpg")))
                written.incrementAndGet()
            }
        }

        delay(500)
        assertTrue(written.get() < 100, "the writing call should be held up by the full buffer, but wrote ${written.get()}")
        gate.complete(Unit)
        withTimeout(20_000) { writer.join() }
        withTimeout(20_000) { while (received.size < 100) delay(10) }

        assertEquals((0 until 100).map { PathKey("P$it.JPG") }, received.map { it.photosAdded.single().nameKey })
        collector.cancel()
        catalog.close()
    }

    @Test
    fun `a write can commit while another write waits for a slow collector`() = runBlocking<Unit> {
        val catalog = open()
        val gate = CompletableDeferred<Unit>()
        val subscribed = CompletableDeferred<Unit>()
        val collector = launch(Dispatchers.Default) {
            catalog.changes.onSubscription { subscribed.complete(Unit) }.collect { gate.await() }
        }
        subscribed.await()
        val finished = AtomicInteger()
        val writers = listOf("a", "b").map { prefix ->
            launch(Dispatchers.Default) {
                repeat(100) {
                    photoIds(catalog.putImagesAt(fotos, at(fotos, "$prefix$it.jpg")))
                    finished.incrementAndGet()
                }
            }
        }

        delay(1_000)
        // Both writers are now stuck waiting to emit. Each has committed the write it is stuck on, so two
        // rows are in the catalog beyond the calls that have returned.
        val committed = select("SELECT COUNT(*) FROM image_file").single()!!.toInt()
        assertTrue(committed >= finished.get() + 2, "committed $committed rows, but only ${finished.get()} calls returned")
        gate.complete(Unit)
        withTimeout(30_000) { writers.forEach { it.join() } }
        collector.cancel()
        catalog.close()
    }

    @Test
    fun `a transaction that fails emits nothing`() = runBlocking<Unit> {
        val catalog = open()
        okIds(catalog.addTrackedFolders(listOf(folder("Photos", "C:\\One")), completingWelcome = false))
        val sets = collecting(catalog)

        assertFails { catalog.addTrackedFolders(listOf(folder("PHOTOS", "C:\\Two")), completingWelcome = false) }
        assertFailsWith<IllegalArgumentException> { catalog.putImagesAt(fotos, at("C:\\Other", "a.jpg")) }
        delay(300)

        assertEquals(emptyList(), sets.sets.toList())
        sets.job.cancel()
        catalog.close()
    }

    @Test
    fun `a transaction that runs out of space emits nothing`() = runBlocking<Unit> {
        val catalog = reopenTight(open())
        val sets = collecting(catalog)

        assertEquals(SaveResult.DiskFull, catalog.addTrackedFolders(bigFolders(), completingWelcome = false))
        delay(300)

        assertEquals(emptyList(), sets.sets.toList())
        sets.job.cancel()
        catalog.close()
    }

    // ---- Generation ----

    @Test
    fun `the catalog's development generation is three`() {
        assertEquals(3L, CatalogDb.GENERATION)
    }

    @Test
    fun `a catalog of the previous generation is replaced by an empty one with a new identity`() = runBlocking<Unit> {
        val first = open()
        okIds(first.addTrackedFolders(listOf(folder("Pictures", "C:\\Pictures")), completingWelcome = true))
        val oldIdentity = first.identity
        first.close()
        update("UPDATE store_meta SET generation = 2")

        val result = CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers)

        assertEquals(Replacement.OTHER_GENERATION, assertIs<StoreOpenResult.Opened<CatalogDb>>(result).replacement)
        val replaced = result.opened()
        assertNotEquals(oldIdentity, replaced.identity)
        assertEquals(emptyList<TrackedFolder>(), replaced.trackedFolders())
        assertEquals(AppState(welcomeCompleted = false, startedAgain = false), replaced.appState())
        replaced.close()
    }
}
