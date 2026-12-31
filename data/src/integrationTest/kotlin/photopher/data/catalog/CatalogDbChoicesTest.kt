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
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.ChoiceMade
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.ImageCounts
import photopher.core.ports.SaveResult
import photopher.core.scan.WalkFindings
import photopher.data.location
import photopher.data.opened
import photopher.data.realDispatchers
import photopher.data.record
import java.nio.file.Path
import java.sql.DriverManager
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The user's own choices about images: how they are written, undone and announced, against a real SQLite file. */
class CatalogDbChoicesTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("catalog.db")
    private val drive = DriveIdentity("drive-1")
    private val pics = "C:\\Pics"

    private fun open(properties: Map<String, String> = emptyMap()) =
        CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers, properties).opened()

    /** The catalog again, with no room for one more page. */
    private fun reopenFull(catalog: CatalogDb): CatalogDb {
        catalog.close()
        val pages = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
            connection.createStatement().use { statement ->
                // Packs the rows, so that any that grows needs a new page.
                statement.execute("VACUUM")
                statement.executeQuery("PRAGMA page_count").use { it.next(); it.getLong(1) }
            }
        }
        return open(mapOf("max_page_count" to pages.toString()))
    }

    private fun photo(name: String, folder: String = pics) = ImageAtLocation(location(name, folder), record())
    private fun leftOut(name: String, folder: String = pics) = ImageAtLocation(location(name, folder), record().copy(autoVerdict = Verdict.LEFT_OUT))

    private suspend fun CatalogDb.put(vararg items: ImageAtLocation): List<PhotoId> =
        assertIs<SaveResult.Ok<List<PhotoId>>>(putImagesAt(pics, items.toList())).value

    private suspend fun CatalogDb.miss(id: PhotoId) =
        assertIs<SaveResult.Ok<List<PhotoId>>>(markMissing(drive, WalkFindings(pics, setOf(pics), setOf(id), emptyList())))

    private suspend fun CatalogDb.choose(from: Verdict, choice: Verdict, ids: List<PhotoId>): List<ChoiceMade> =
        assertIs<SaveResult.Ok<List<ChoiceMade>>>(chooseImages(ids, from, choice)).value

    private suspend fun CatalogDb.choose(from: Verdict, choice: Verdict, id: PhotoId): List<ChoiceMade> = choose(from, choice, listOf(id))

    private suspend fun CatalogDb.undo(made: List<ChoiceMade>, changes: Boolean = true) = assertEquals(SaveResult.Ok(changes), undoChoices(made))

    private suspend fun CatalogDb.verdicts(): Map<PhotoId, Verdict> = storedFilesIn(drive, pics).associate { it.id to it.verdict }

    /** Runs [write] and gives every change set announced by it. */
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

    // ---- Making a choice ----

    @Test
    fun `an image said to be a photo joins the photos and leaves the left-out images, with one change set`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b) = catalog.put(leftOut("a.png"), leftOut("b.png"))
            val change = catalog.changesOf {
                assertEquals(listOf(ChoiceMade(a, before = null, now = Verdict.PHOTO)), catalog.choose(Verdict.LEFT_OUT, Verdict.PHOTO, a))
            }.single()
            val library = catalog.loadLibrary()
            assertEquals(library.photos, change.photosAdded, "announced with the values the library shows")
            assertEquals(listOf(a), library.photos.map { it.id })
            assertEquals(setOf(b), library.leftOut)
            assertEquals(listOf(b), catalog.leftOutImages().map { it.id })
        }
    }

    @Test
    fun `images said to be no photos are in neither place, whatever their number, with one change set`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b, c) = catalog.put(leftOut("a.png"), leftOut("b.png"), leftOut("c.png"))
            val change = catalog.changesOf { catalog.choose(Verdict.LEFT_OUT, Verdict.NOT_PHOTO, listOf(a, b)) }.single()
            assertEquals(listOf(a, b), change.imagesNotPhotos)
            assertEquals(listOf(a, b), change.previewsGone)
            assertEquals(setOf(c), catalog.loadLibrary().leftOut)
            assertEquals(emptyList(), catalog.loadLibrary().photos)
            assertEquals(ImageCounts(photos = 0, leftOut = 1), catalog.imageCountsUnder(drive, pics, emptyList()))
        }
    }

    @Test
    fun `a photo taken out waits among the left-out images, and is counted and listed there after a restart`() = runBlocking<Unit> {
        val a = open().use { catalog ->
            val a = catalog.put(photo("a.png")).single()
            val change = catalog.changesOf { catalog.choose(Verdict.PHOTO, Verdict.LEFT_OUT, a) }.single()
            assertEquals(listOf(a), change.imagesLeftOut)
            a
        }
        open().use { catalog ->
            assertEquals(emptyList(), catalog.loadLibrary().photos)
            assertEquals(setOf(a), catalog.loadLibrary().leftOut)
            assertEquals(listOf(a), catalog.leftOutImages().map { it.id })
            assertEquals(ImageCounts(photos = 0, leftOut = 1), catalog.imageCountsUnder(drive, pics, emptyList()))
            assertEquals(Verdict.LEFT_OUT to Verdict.LEFT_OUT, catalog.storedFilesIn(drive, pics).single().let { it.choice to it.verdict })
            assertEquals(Verdict.LEFT_OUT, catalog.image(a)?.verdict)
        }
    }

    @Test
    fun `only present images that are now what the mark was for are changed`() = runBlocking<Unit> {
        open().use { catalog ->
            val (shown, missing, waiting) = catalog.put(photo("a.jpg"), leftOut("b.png"), leftOut("c.png"))
            catalog.miss(missing)
            val made = catalog.choose(Verdict.LEFT_OUT, Verdict.NOT_PHOTO, listOf(shown, missing, waiting, PhotoId(999)))
            assertEquals(listOf(waiting), made.map { it.id })
            assertEquals(Verdict.PHOTO, catalog.verdicts()[shown])
            assertEquals(emptyList(), catalog.changesOf { assertEquals(emptyList(), catalog.choose(Verdict.LEFT_OUT, Verdict.PHOTO, waiting)) })
        }
    }

    // ---- Undo ----

    @Test
    fun `undo puts each image back to the choice it had, which may be none`() = runBlocking<Unit> {
        open().use { catalog ->
            val (never, takenOut) = catalog.put(leftOut("a.png"), photo("b.jpg"))
            catalog.choose(Verdict.PHOTO, Verdict.LEFT_OUT, takenOut)
            for (mark in listOf(Verdict.PHOTO, Verdict.NOT_PHOTO)) {
                val made = catalog.choose(Verdict.LEFT_OUT, mark, listOf(never, takenOut))
                assertEquals(listOf(null, Verdict.LEFT_OUT), made.map { it.before })
                val change = catalog.changesOf { catalog.undo(made) }.single()
                assertEquals(listOf(never, takenOut), change.imagesLeftOut)
                assertEquals(mapOf(never to Verdict.LEFT_OUT, takenOut to Verdict.LEFT_OUT), catalog.verdicts(), "$mark")
                assertEquals(listOf(null, Verdict.LEFT_OUT), catalog.storedFilesIn(drive, pics).sortedBy { it.id.value }.map { it.choice })
            }
        }
    }

    @Test
    fun `undoing a photo taken out makes it a photo again, by the filter or by her earlier choice`() = runBlocking<Unit> {
        open().use { catalog ->
            val (judged, chosen) = catalog.put(photo("a.jpg"), leftOut("b.png"))
            catalog.choose(Verdict.LEFT_OUT, Verdict.PHOTO, chosen)
            val before = catalog.loadLibrary().photos.toSet()
            val made = catalog.choose(Verdict.PHOTO, Verdict.LEFT_OUT, listOf(judged, chosen))
            val change = catalog.changesOf { catalog.undo(made) }.single()
            assertEquals(before, change.photosAdded.toSet())
            assertEquals(before, catalog.loadLibrary().photos.toSet())
        }
    }

    @Test
    fun `undo leaves alone an image that has gone or has another choice by now`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b, c) = catalog.put(photo("a.jpg"), photo("b.jpg"), photo("c.jpg"))
            val made = catalog.choose(Verdict.PHOTO, Verdict.LEFT_OUT, listOf(a, b, c))
            catalog.choose(Verdict.LEFT_OUT, Verdict.NOT_PHOTO, b)
            catalog.miss(c)
            catalog.undo(made)
            assertEquals(mapOf(a to Verdict.PHOTO, b to Verdict.NOT_PHOTO, c to Verdict.LEFT_OUT), catalog.verdicts())
            assertEquals(emptyList(), catalog.changesOf { catalog.undo(made, changes = false) }, "a second undo changes nothing")
        }
    }

    // ---- The list, with images that no longer wait ----

    @Test
    fun `the list also has the images asked for that no longer wait, each once, and none that is unknown`() = runBlocking<Unit> {
        open().use { catalog ->
            val (photo, waiting, marked) = catalog.put(photo("a.jpg"), leftOut("b.png"), leftOut("c.png"))
            catalog.choose(Verdict.LEFT_OUT, Verdict.PHOTO, marked)
            val listed = catalog.leftOutImages(also = setOf(waiting, marked, PhotoId(999)))
            assertEquals(listOf(waiting, marked), listed.map { it.id }.sortedBy { it.value })
            assertEquals("c.png", listed.single { it.id == marked }.location.fileName)
            assertEquals(false, photo in listed.map { it.id })
        }
    }

    @Test
    fun `an image whose file has gone is not listed, although asked for`() = runBlocking<Unit> {
        open().use { catalog ->
            val (marked, gone) = catalog.put(leftOut("a.png"), leftOut("b.png"))
            catalog.choose(Verdict.LEFT_OUT, Verdict.NOT_PHOTO, listOf(marked, gone))
            catalog.miss(gone)
            assertEquals(listOf(marked), catalog.leftOutImages(also = setOf(marked, gone)).map { it.id })
        }
    }

    // ---- Later checks ----

    @Test
    fun `an image said to be no photo is announced when its file comes back, and not when it is only read again`() = runBlocking<Unit> {
        open().use { catalog ->
            val a = catalog.put(leftOut("a.png")).single()
            catalog.choose(Verdict.LEFT_OUT, Verdict.NOT_PHOTO, a)
            assertEquals(emptyList(), catalog.changesOf { catalog.put(leftOut("a.png")) }.flatMap { it.imagesNotPhotos })
            catalog.miss(a)
            assertEquals(listOf(a), catalog.changesOf { catalog.put(leftOut("a.png")) }.flatMap { it.imagesNotPhotos })
        }
    }

    @Test
    fun `a choice stays with its image when the file is read again, and goes when a different file takes its place`() = runBlocking<Unit> {
        for (choice in Verdict.entries) open().use { catalog ->
            val name = "$choice.png"
            // Each choice against what the filter would say, so the choice is what decides.
            val item = if (choice == Verdict.PHOTO) leftOut(name) else photo(name)
            val id = catalog.put(item).single()
            catalog.choose(item.record.autoVerdict, choice, id)
            assertEquals(listOf(id), catalog.put(item), "$choice: the same row")
            assertEquals(choice, catalog.verdicts()[id])
            val new = catalog.put(item.copy(replacing = id)).single()
            assertEquals(item.record.autoVerdict, catalog.verdicts()[new], "$choice: judged by the filter alone")
        }
    }

    // ---- A full disk ----

    @Test
    fun `a mark that finds the disk full changes nothing and announces nothing`() = runBlocking<Unit> {
        val first = open()
        val ids = first.put(*(1..500).map { leftOut("$it.png") }.toTypedArray())
        reopenFull(first).use { catalog ->
            val changes = catalog.changesOf {
                assertEquals(SaveResult.DiskFull, catalog.chooseImages(ids, Verdict.LEFT_OUT, Verdict.NOT_PHOTO))
            }
            assertEquals(emptyList(), changes)
            assertEquals(ids.toSet(), catalog.loadLibrary().leftOut)
        }
    }

    @Test
    fun `an undo that finds the disk full changes nothing`() = runBlocking<Unit> {
        val first = open()
        val ids = first.put(*(1..500).map { photo("$it.png") }.toTypedArray())
        // The choice undone is shorter than the one it goes back to, so the rows grow.
        first.choose(Verdict.PHOTO, Verdict.LEFT_OUT, ids)
        val made = first.choose(Verdict.LEFT_OUT, Verdict.PHOTO, ids)
        reopenFull(first).use { catalog ->
            assertEquals(SaveResult.DiskFull, catalog.undoChoices(made))
            assertEquals(500, catalog.loadLibrary().photos.size)
        }
    }
}
