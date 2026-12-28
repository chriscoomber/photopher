package photopher.data.catalog

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.ChangeSet
import photopher.core.photo.PhotoId
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.ImageCounts
import photopher.core.ports.LeftOutImage
import photopher.core.ports.SaveResult
import photopher.core.scan.WalkFindings
import photopher.data.location
import photopher.data.opened
import photopher.data.realDispatchers
import photopher.data.record
import java.nio.file.Path
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** What the catalog keeps and announces about images that are not photos, against a real SQLite file. */
class CatalogDbLeftOutTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("catalog.db")
    private val drive = DriveIdentity("drive-1")
    private val pics = "C:\\Pics"

    private fun open() = CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers).opened()

    private fun photo(name: String, folder: String = pics) = ImageAtLocation(location(name, folder), record())
    private fun leftOut(name: String, folder: String = pics) = ImageAtLocation(location(name, folder), record().copy(autoVerdict = Verdict.LEFT_OUT))

    private suspend fun CatalogDb.put(vararg items: ImageAtLocation): List<PhotoId> =
        assertIs<SaveResult.Ok<List<PhotoId>>>(putImagesAt(pics, items.toList())).value

    private suspend fun CatalogDb.miss(id: PhotoId) =
        assertIs<SaveResult.Ok<List<PhotoId>>>(markMissing(drive, WalkFindings(pics, setOf(pics, "$pics\\WhatsApp"), setOf(id), emptyList())))

    /** Writes a choice of the user's as later screens will. */
    private fun choose(id: PhotoId, verdict: Verdict) = DriverManager.getConnection("jdbc:sqlite:$file").use {
        it.createStatement().executeUpdate("UPDATE image_file SET user_verdict = '$verdict' WHERE id = ${id.value}")
    }

    /** Runs [write] and gives the change set it announced. */
    private suspend fun CatalogDb.changeOf(write: suspend () -> Unit): ChangeSet {
        val subscribed = CompletableDeferred<Unit>()
        val change = CoroutineScope(Dispatchers.IO).async {
            withTimeout(5_000) { changes.onSubscription { subscribed.complete(Unit) }.first() }
        }
        subscribed.await()
        write()
        return change.await()
    }

    @Test
    fun `a new left-out image is announced as left out, not as a photo`() = runBlocking<Unit> {
        open().use { catalog ->
            var ids = emptyList<PhotoId>()
            val change = catalog.changeOf { ids = catalog.put(photo("a.jpg"), leftOut("b.png")) }
            assertEquals(listOf(ids[0]), change.photosAdded.map { it.id })
            assertEquals(listOf(ids[1]), change.imagesLeftOut)
        }
    }

    @Test
    fun `an image judged the other way moves between the photos and the left-out images, keeping its ID`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b) = catalog.put(photo("a.png"), leftOut("b.png"))
            val change = catalog.changeOf { assertEquals(listOf(a, b), catalog.put(leftOut("a.png"), photo("b.png"))) }
            assertEquals(listOf(a), change.imagesLeftOut)
            assertEquals(listOf(b), change.photosChanged.map { it.id })
            assertEquals(emptyList(), change.photosAdded)
        }
    }

    @Test
    fun `a missing left-out image that is back is announced as left out`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a) = catalog.put(leftOut("a.png"))
            catalog.miss(a)
            val change = catalog.changeOf { catalog.put(leftOut("a.png")) }
            assertEquals(listOf(a), change.imagesLeftOut)
            assertEquals(emptyList(), change.photosReturned)
        }
    }

    @Test
    fun `the library's load has the present left-out images apart from the photos`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b, c) = catalog.put(photo("a.jpg"), leftOut("b.png"), leftOut("c.png"))
            catalog.miss(c)
            val library = catalog.loadLibrary()
            assertEquals(listOf(a), library.photos.map { it.id })
            assertEquals(setOf(b), library.leftOut)
        }
    }

    @Test
    fun `lists the present left-out images with where they are`() = runBlocking<Unit> {
        open().use { catalog ->
            val (_, b, c) = catalog.put(photo("a.jpg"), leftOut("b.png", "$pics\\WhatsApp"), leftOut("c.png"))
            catalog.miss(c)
            val folder = catalog.loadLibrary().folders.single { it.path == "$pics\\WhatsApp" }.id
            assertEquals(listOf(LeftOutImage(b, folder, location("b.png", "$pics\\WhatsApp"))), catalog.leftOutImages())
        }
    }

    @Test
    fun `counts a folder's photos and left-out images apart`() = runBlocking<Unit> {
        open().use { catalog ->
            catalog.put(photo("a.jpg"), leftOut("b.png"), leftOut("c.png", "$pics\\2020"), leftOut("d.png", "$pics\\Private"))
            assertEquals(ImageCounts(photos = 1, leftOut = 2), catalog.imageCountsUnder(drive, pics, listOf("$pics\\Private")))
            assertEquals(ImageCounts(0, 0), catalog.imageCountsUnder(DriveIdentity("other"), pics, emptyList()))
        }
    }

    @Test
    fun `the user's choice wins over the filter's verdict in everything read and announced`() = runBlocking<Unit> {
        open().use { catalog ->
            val (a, b) = catalog.put(leftOut("a.png"), photo("b.jpg"))
            choose(a, Verdict.PHOTO)
            choose(b, Verdict.NOT_PHOTO)
            assertEquals(mapOf(a to Verdict.PHOTO, b to Verdict.NOT_PHOTO), catalog.storedFilesIn(drive, pics).associate { it.id to it.verdict })
            assertEquals(emptyList(), catalog.leftOutImages())
            assertEquals(emptySet(), catalog.loadLibrary().leftOut)
            val change = catalog.changeOf { catalog.put(leftOut("a.png"), photo("b.jpg")) }
            assertEquals(listOf(a), change.photosChanged.map { it.id })
            assertEquals(emptyList(), change.imagesLeftOut)
        }
    }
}
