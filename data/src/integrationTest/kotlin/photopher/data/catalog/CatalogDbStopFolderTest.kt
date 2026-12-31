package photopher.data.catalog

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.ChangeSet
import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.DriveDetails
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.SaveResult
import photopher.core.scan.SkipReason
import photopher.core.scan.SkippedItem
import photopher.core.scan.SkippedKind
import photopher.core.scan.WalkFindings
import photopher.core.tracking.NameRules
import photopher.core.tracking.NewTrackedFolder
import photopher.data.opened
import photopher.data.realDispatchers
import photopher.data.record
import java.nio.file.Path
import java.sql.DriverManager
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Forgetting a folder that is no longer used, against a real SQLite file in a temp folder. */
class CatalogDbStopFolderTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("catalog.db")
    private val drive = DriveIdentity("drive-1")

    private fun open(properties: Map<String, String> = emptyMap()) =
        CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers, properties).opened()

    private fun <T> SaveResult<T>.value(): T = assertIs<SaveResult.Ok<T>>(this).value

    private suspend fun CatalogDb.track(path: String, reached: Boolean = false, on: DriveIdentity = drive): TrackedFolderId = addTrackedFolders(
        listOf(NewTrackedFolder(DriveDetails(on, "Photos"), path, "$path $on", NameRules.nameKey("$path $on"), reached, 1_000L)), completingWelcome = false,
    ).value().single()

    /** Stores one image for each of [paths], as the look at [root] does. */
    private suspend fun CatalogDb.put(root: String, vararg paths: String, on: DriveIdentity = drive): List<PhotoId> = putImagesAt(
        root, paths.map { ImageAtLocation(ImageLocation(on, it.substringBeforeLast('\\'), it.substringAfterLast('\\')), record()) },
    ).value()

    private suspend fun CatalogDb.photos() = loadLibrary().photos.map { it.id }.toSet()

    private suspend fun CatalogDb.folderPaths() = loadLibrary().folders.map { it.path }.toSet()

    private suspend fun CatalogDb.makeMissing(root: String, id: PhotoId) = markMissing(drive, WalkFindings(root, foldersListed(root), setOf(id), emptyList())).value()

    private suspend fun CatalogDb.foldersListed(root: String) = folderPaths().filter { it.startsWith(root) }.toSet()

    /** The one number [sql] gives, read straight from the file. */
    private fun count(sql: String): Int = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
        connection.createStatement().use { statement -> statement.executeQuery(sql).use { it.next(); it.getInt(1) } }
    }

    /** Every change set [write] announces. */
    private suspend fun CatalogDb.changesOf(write: suspend () -> Unit): List<ChangeSet> {
        val seen = CopyOnWriteArrayList<ChangeSet>()
        val subscribed = CompletableDeferred<Unit>()
        val scope = CoroutineScope(Dispatchers.IO + Job())
        scope.launch { changes.onSubscription { subscribed.complete(Unit) }.collect { seen += it } }
        subscribed.await()
        write()
        // A last write whose change set says that every one before it has arrived.
        completeWelcome()
        withTimeout(5_000) { while (seen.none { it.appState != null }) delay(5) }
        scope.cancel()
        return seen.filter { it.appState == null }
    }

    @Test
    fun `everything known of the folder goes, missing images and choices included, and holds after reopening`() = runBlocking<Unit> {
        open().use { catalog ->
            val pics = catalog.track("C:\\Pics")
            catalog.track("C:\\Other")
            val (shown, missing, leftOut) = catalog.put("C:\\Pics", "C:\\Pics\\a.jpg", "C:\\Pics\\2019\\May\\b.jpg", "C:\\Pics\\2019\\c.jpg")
            val other = catalog.put("C:\\Other", "C:\\Other\\d.jpg").single()
            val mixed = catalog.makeAlbum("Mixed", "mixed", setOf(shown, missing, other), 0).value()
            val emptied = catalog.makeAlbum("Emptied", "emptied", setOf(missing), 0).value()
            catalog.chooseImages(listOf(leftOut), Verdict.PHOTO, Verdict.LEFT_OUT)
            catalog.makeMissing("C:\\Pics", missing)
            val changes = catalog.changesOf { assertEquals(SaveResult.Ok(true), catalog.forgetTrackedFolder(pics)) }.single()

            assertEquals(setOf(shown, missing, leftOut), changes.photosRemoved.toSet())
            assertEquals(3, changes.foldersRemoved.size)
            assertEquals(listOf(pics), changes.trackedFoldersRemoved)
            assertEquals(ChangeSet(photosRemoved = changes.photosRemoved, foldersRemoved = changes.foldersRemoved, trackedFoldersRemoved = listOf(pics)), changes)
            val library = catalog.loadLibrary()
            assertEquals(listOf(other), library.photos.map { it.id })
            assertEquals(listOf("C:\\Other"), library.folders.map { it.path })
            assertEquals(emptySet(), library.leftOut)
            assertEquals(mapOf(mixed.id to setOf(other), emptied.id to emptySet()), library.albums.associate { it.id to it.photos })
            assertNull(catalog.image(missing))
        }
        open().use { assertEquals(listOf("C:\\Other"), it.trackedFolders().map { folder -> folder.path }) }
        assertEquals(1, count("SELECT COUNT(*) FROM image_file"))
        assertEquals(1, count("SELECT COUNT(*) FROM album_photo"))
    }

    @Test
    fun `the same images added again are new ones, in no album and without a choice`() = runBlocking<Unit> {
        open().use { catalog ->
            val old = catalog.put("C:\\Pics", "C:\\Pics\\a.jpg").single()
            val first = catalog.track("C:\\Pics")
            catalog.makeAlbum("Best", "best", setOf(old), 0)
            catalog.chooseImages(listOf(old), Verdict.PHOTO, Verdict.LEFT_OUT)
            catalog.forgetTrackedFolder(first)
            catalog.track("C:\\Pics")
            val new = catalog.put("C:\\Pics", "C:\\Pics\\a.jpg").single()
            assertTrue(new.value > old.value)
            assertNull(catalog.image(new)?.choice)
            assertEquals(emptySet(), catalog.loadLibrary().albums.single().photos)
        }
    }

    @Test
    fun `stopping a folder that the one around it reaches takes only its own row away`() = runBlocking<Unit> {
        open().use { catalog ->
            catalog.track("C:\\Pics")
            val holidays = catalog.track("C:\\Pics\\Holidays", reached = true)
            catalog.put("C:\\Pics", "C:\\Pics\\a.jpg", "C:\\Pics\\Holidays\\b.jpg")
            val before = catalog.loadLibrary()
            assertEquals(listOf(ChangeSet(trackedFoldersRemoved = listOf(holidays))), catalog.changesOf { catalog.forgetTrackedFolder(holidays) })
            assertEquals(before.copy(trackedFolders = before.trackedFolders.take(1)), catalog.loadLibrary())
        }
    }

    @Test
    fun `a chosen folder inside keeps everything, and hangs under nothing that went`() = runBlocking<Unit> {
        open().use { catalog ->
            val pics = catalog.track("C:\\Pics")
            val holidays = catalog.track("C:\\Pics\\Years\\Holidays", reached = true)
            val (gone, stays, missing, below) = catalog.put(
                "C:\\Pics", "C:\\Pics\\Years\\a.jpg", "C:\\Pics\\Years\\Holidays\\b.jpg", "C:\\Pics\\Years\\Holidays\\c.jpg", "C:\\Pics\\Years\\Holidays\\Day\\d.jpg",
            )
            catalog.makeAlbum("Best", "best", setOf(gone, stays, missing), 0)
            catalog.chooseImages(listOf(below), Verdict.PHOTO, Verdict.LEFT_OUT)
            catalog.makeMissing("C:\\Pics", missing)
            val change = catalog.changesOf { catalog.forgetTrackedFolder(pics) }.single()

            assertEquals(listOf(gone), change.photosRemoved)
            assertEquals(listOf("C:\\Pics\\Years\\Holidays" to null), change.foldersPut.map { it.path to it.parent })
            assertEquals(listOf(holidays to false), change.trackedFoldersChanged.map { it.id to it.reachedByOuter })
            val library = catalog.loadLibrary()
            assertEquals(setOf("C:\\Pics\\Years\\Holidays", "C:\\Pics\\Years\\Holidays\\Day"), library.folders.map { it.path }.toSet())
            val top = library.folders.single { it.path.endsWith("Holidays") }
            assertNull(top.parent)
            assertEquals(top.id, library.folders.single { it.path.endsWith("Day") }.parent)
            assertEquals(setOf(stays, missing), library.albums.single().photos)
            assertEquals(setOf(below), library.leftOut)
            assertFalse(library.trackedFolders.single().reachedByOuter)
        }
    }

    @Test
    fun `a folder and one inside a hidden folder of it leave each other's images alone, whichever is stopped`() = runBlocking<Unit> {
        for (stopOuter in listOf(true, false)) {
            java.nio.file.Files.deleteIfExists(file)
            open().use { catalog ->
                val pics = catalog.track("C:\\Pics")
                val wedding = catalog.track("C:\\Pics\\Private\\Wedding")
                val outer = catalog.put("C:\\Pics", "C:\\Pics\\a.jpg").single()
                val inner = catalog.put("C:\\Pics\\Private\\Wedding", "C:\\Pics\\Private\\Wedding\\b.jpg").single()
                catalog.forgetTrackedFolder(if (stopOuter) pics else wedding)
                assertEquals(setOf(if (stopOuter) inner else outer), catalog.photos())
                assertEquals(setOf(if (stopOuter) "C:\\Pics\\Private\\Wedding" else "C:\\Pics"), catalog.folderPaths())
            }
        }
    }

    @Test
    fun `skipped items below it go, but not those of a folder that stays`() = runBlocking<Unit> {
        open().use { catalog ->
            val pics = catalog.track("C:\\Pics")
            catalog.track("C:\\Pics\\Holidays", reached = true)
            fun skipped(path: String) = SkippedItem(drive, path, SkippedKind.FILE, SkipReason.DAMAGED)
            catalog.replaceSkippedItems(drive, "C:\\Pics", emptyList(), listOf(skipped("C:\\Pics\\x.jpg"), skipped("C:\\Pics\\Holidays\\y.jpg")), 0)
            assertTrue(catalog.changesOf { catalog.forgetTrackedFolder(pics) }.single().skippedItemsReplaced)
        }
        assertEquals(1, count("SELECT COUNT(*) FROM skipped_item"))
        assertEquals(1, count("SELECT COUNT(*) FROM skipped_item WHERE path LIKE '%y.jpg'"))
    }

    @Test
    fun `the drive goes with the last folder on it, and the same place on another drive is left alone`() = runBlocking<Unit> {
        val other = DriveIdentity("drive-2")
        open().use { catalog ->
            val first = catalog.track("E:\\Pics")
            catalog.track("E:\\Pics", on = other)
            catalog.put("E:\\Pics", "E:\\Pics\\a.jpg")
            catalog.replaceSkippedItems(drive, "E:\\Pics", emptyList(), listOf(SkippedItem(drive, "E:\\Pics\\x.jpg", SkippedKind.FILE, SkipReason.DAMAGED)), 0)
            val stays = catalog.put("E:\\Pics", "E:\\Pics\\a.jpg", on = other).single()
            catalog.forgetTrackedFolder(first)
            assertEquals(setOf(stays), catalog.photos())
        }
        assertEquals(1, count("SELECT COUNT(*) FROM drive"))
        assertEquals(1, count("SELECT COUNT(*) FROM drive WHERE identity = 'drive-2'"))
    }

    @Test
    fun `a folder that is not tracked changes and announces nothing`() = runBlocking<Unit> {
        open().use { catalog ->
            catalog.track("C:\\Pics")
            assertEquals(emptyList(), catalog.changesOf { assertEquals(SaveResult.Ok(false), catalog.forgetTrackedFolder(TrackedFolderId(99))) })
        }
    }

    @Test
    fun `a full disk changes nothing`() = runBlocking<Unit> {
        open().use { catalog ->
            catalog.track("C:\\Pics")
            catalog.put("C:\\Pics", *(1..200).map { "C:\\Pics\\$it.jpg" }.toTypedArray())
        }
        // Any write at all then finds the disk full: SQLite may use no page more, and every page is needed by a table that fills them.
        DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
            connection.createStatement().use {
                it.execute("CREATE TRIGGER disk_is_full BEFORE DELETE ON tracked_folder BEGIN INSERT INTO album(name, name_key, created_at) VALUES (zeroblob(50000000), 'x', 0); END")
            }
        }
        open(mapOf("max_page_count" to "500")).use { catalog ->
            val before = catalog.loadLibrary()
            assertEquals(emptyList(), catalog.changesOf { assertEquals(SaveResult.DiskFull, catalog.forgetTrackedFolder(before.trackedFolders.single().id)) })
            assertEquals(before, catalog.loadLibrary())
        }
    }

    @Test
    fun `any choice about a present image that would go is found, whatever it says`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b, inner) = catalog.put("C:\\Pics", "C:\\Pics\\Sub\\a.jpg", "C:\\Pics\\b.jpg", "C:\\Pics\\Holidays\\c.jpg")
            suspend fun any(except: List<String> = emptyList()) = catalog.anyChoiceUnder(drive, "C:\\Pics", except)
            assertFalse(any())
            catalog.chooseImages(listOf(inner), Verdict.PHOTO, Verdict.LEFT_OUT)
            assertTrue(any())
            assertFalse(any(except = listOf("C:\\Pics\\Holidays")))
            catalog.chooseImages(listOf(a), Verdict.PHOTO, Verdict.LEFT_OUT)
            catalog.chooseImages(listOf(a), Verdict.LEFT_OUT, Verdict.NOT_PHOTO)
            assertTrue(any(except = listOf("C:\\Pics\\Holidays")))
            catalog.makeMissing("C:\\Pics", a)
            assertFalse(any(except = listOf("C:\\Pics\\Holidays")), "a choice about a missing image is not spoken of")
            assertFalse(catalog.anyChoiceUnder(DriveIdentity("unknown"), "C:\\Pics", emptyList()))
            assertEquals(setOf(b), catalog.photos())
        }
    }
}
