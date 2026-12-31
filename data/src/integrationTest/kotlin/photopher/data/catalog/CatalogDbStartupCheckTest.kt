package photopher.data.catalog

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import photopher.core.library.ChangeMark
import photopher.core.library.ChangeSet
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.place.DriveIdentity
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.ImageAtLocation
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
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The catalog's presence and replacement writes, and the change sets they announce, against a real SQLite file. */
class CatalogDbStartupCheckTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("catalog.db")
    private val drive = DriveIdentity("drive-1")
    private val fotos = "C:\\Fotos"

    private fun open() = CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers).opened()

    private fun presenceOf(id: PhotoId): String = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
        connection.createStatement().executeQuery("SELECT presence FROM image_file WHERE id = ${id.value}").use {
            if (it.next()) it.getString(1) else "none"
        }
    }

    private fun rowCount(): Int = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
        connection.createStatement().executeQuery("SELECT COUNT(*) FROM image_file").use { it.next(); it.getInt(1) }
    }

    private fun ids(result: SaveResult<List<PhotoId>>) = assertIs<SaveResult.Ok<List<PhotoId>>>(result).value

    private suspend fun put(catalog: CatalogDb, folder: String, vararg names: String, size: Long = 1): List<PhotoId> =
        ids(catalog.putImagesAt(fotos, names.map { ImageAtLocation(location(it, folder), record(size = size)) }))

    private fun findings(
        listed: Set<String> = emptySet(),
        notFound: Set<PhotoId> = emptySet(),
        keep: List<String> = emptyList(),
        root: String = fotos,
    ) = WalkFindings(root, listed, notFound, keep)

    /** Runs [body] with every change set the catalog announces meanwhile collected. */
    private fun <T> collecting(catalog: CatalogDb, body: suspend (List<ChangeSet>) -> T): T = runBlocking {
        val sets = CopyOnWriteArrayList<ChangeSet>()
        val subscribed = CompletableDeferred<Unit>()
        val job = launch(Dispatchers.Default) { catalog.changes.onSubscription { subscribed.complete(Unit) }.collect { sets += it } }
        subscribed.await()
        try {
            body(sets)
        } finally {
            job.cancel()
        }
    }

    private suspend fun List<ChangeSet>.awaitCount(count: Int) = withTimeout(10_000) { while (size < count) delay(10) }

    @Test
    fun `a mark comes after the change sets of the writes before it, and alone`() {
        val catalog = open()
        collecting(catalog) { sets ->
            put(catalog, fotos, "a.jpg")
            catalog.markMissing(drive, findings())
            val mark = ChangeMark()
            catalog.announce(mark)
            sets.awaitCount(3)
            assertEquals(listOf(null, null, mark), sets.map { it.mark })
            assertEquals(ChangeSet(mark = mark), sets[2])
        }
        catalog.close()
    }

    // ---- the batch write's kinds of change ----

    @Test
    fun `a batch write announces new rows as added and rows updated while present as changed`() {
        val catalog = open()
        collecting(catalog) { sets ->
            val first = put(catalog, fotos, "a.jpg")
            val again = put(catalog, fotos, "a.jpg", "b.jpg", size = 2)
            sets.awaitCount(2)
            assertEquals(first[0], again[0])
            assertEquals(listOf(first[0]), sets[1].photosChanged.map { it.id })
            assertEquals(listOf(again[1]), sets[1].photosAdded.map { it.id })
            assertEquals(emptyList(), sets[1].photosReturned)
        }
        catalog.close()
    }

    @Test
    fun `a missing row written again is present again with its ID and is announced as returned`() {
        val catalog = open()
        collecting(catalog) { sets ->
            val id = put(catalog, fotos, "a.jpg").single()
            ids(catalog.markMissing(drive, findings()))
            val again = put(catalog, fotos, "a.jpg").single()
            sets.awaitCount(3)
            assertEquals(id, again)
            assertEquals("PRESENT", presenceOf(id))
            assertEquals(listOf(id), sets[2].photosReturned.map { it.id })
            assertEquals(emptyList(), sets[2].photosChanged)
        }
        catalog.close()
    }

    @Test
    fun `a different file at a known place deletes the old row and inserts a new one, announced as replaced and added`() {
        val catalog = open()
        collecting(catalog) { sets ->
            val old = put(catalog, fotos, "a.jpg").single()
            val new = ids(catalog.putImagesAt(fotos, listOf(ImageAtLocation(location("a.jpg"), record(size = 5), replacing = old)))).single()
            sets.awaitCount(2)
            assertNotEquals(old, new)
            assertEquals("none", presenceOf(old))
            assertEquals("PRESENT", presenceOf(new))
            assertEquals(1, rowCount())
            assertEquals(listOf(old), sets[1].photosReplaced)
            assertEquals(listOf(new), sets[1].photosAdded.map { it.id })
        }
        catalog.close()
    }

    @Test
    fun `a missing row taken over by a different file is replaced too`() {
        val catalog = open()
        val old = runBlocking { put(catalog, fotos, "a.jpg").single() }
        runBlocking { ids(catalog.markMissing(drive, findings())) }
        val new = runBlocking {
            ids(catalog.putImagesAt(fotos, listOf(ImageAtLocation(location("a.jpg"), record(size = 5), replacing = old)))).single()
        }
        assertEquals("none", presenceOf(old))
        assertEquals("PRESENT", presenceOf(new))
        catalog.close()
    }

    // ---- missing marking ----

    @Test
    fun `marks missing every present row in a folder the walk did not list`() = runBlocking<Unit> {
        val catalog = open()
        val inRoot = put(catalog, fotos, "a.jpg")
        val inSub = put(catalog, "$fotos\\Sub", "b.jpg")
        val made = ids(catalog.markMissing(drive, findings(listed = setOf(fotos))))
        assertEquals(inSub.toSet(), made.toSet())
        assertEquals("PRESENT", presenceOf(inRoot.single()))
        assertEquals("MISSING", presenceOf(inSub.single()))
        catalog.close()
    }

    @Test
    fun `marks missing the not-found rows of a listed folder and leaves the found ones`() = runBlocking<Unit> {
        val catalog = open()
        val (a, b) = put(catalog, fotos, "a.jpg", "b.jpg")
        val made = ids(catalog.markMissing(drive, findings(listed = setOf(fotos), notFound = setOf(b))))
        assertEquals(listOf(b), made)
        assertEquals("PRESENT", presenceOf(a))
        catalog.close()
    }

    @Test
    fun `leaves the rows under a kept place as they are`() = runBlocking<Unit> {
        val catalog = open()
        val locked = put(catalog, "$fotos\\Locked", "a.jpg")
        val deeper = put(catalog, "$fotos\\Locked\\Deeper", "b.jpg")
        val made = ids(catalog.markMissing(drive, findings(keep = listOf("$fotos\\locked"))))
        assertEquals(emptyList(), made)
        assertEquals("PRESENT", presenceOf(locked.single()))
        assertEquals("PRESENT", presenceOf(deeper.single()))
        catalog.close()
    }

    @Test
    fun `marks only rows the root covers, so a folder whose name only starts with the root's is left alone`() = runBlocking<Unit> {
        val catalog = open()
        val pics = ids(catalog.putImagesAt("C:\\PICS", listOf(ImageAtLocation(location("a.jpg", "C:\\PICS"), record()))))
        val picsOld = ids(catalog.putImagesAt("C:\\PICSOLD", listOf(ImageAtLocation(location("b.jpg", "C:\\PICSOLD"), record()))))
        val made = ids(catalog.markMissing(drive, findings(root = "C:\\PICS")))
        assertEquals(pics, made)
        assertEquals("PRESENT", presenceOf(picsOld.single()))
        catalog.close()
    }

    @Test
    fun `marks only rows on the given drive`() = runBlocking<Unit> {
        val catalog = open()
        val here = put(catalog, fotos, "a.jpg")
        val made = ids(catalog.markMissing(DriveIdentity("another-drive"), findings()))
        assertEquals(emptyList(), made)
        assertEquals("PRESENT", presenceOf(here.single()))
        catalog.close()
    }

    @Test
    fun `announces the IDs made missing, and announces nothing when none were`() {
        val catalog = open()
        collecting(catalog) { sets ->
            val (a, b) = put(catalog, fotos, "a.jpg", "b.jpg")
            ids(catalog.markMissing(drive, findings(listed = setOf(fotos), notFound = setOf(a))))
            ids(catalog.markMissing(drive, findings(listed = setOf(fotos))))
            put(catalog, fotos, "c.jpg")
            sets.awaitCount(3)
            assertEquals(listOf(a), sets[1].photosMadeMissing)
            // The third set is the last put: the second marking changed nothing and said nothing.
            assertEquals(1, sets[2].photosAdded.size)
            assertTrue(b !in sets[1].photosMadeMissing)
        }
        catalog.close()
    }

    @Test
    fun `one row found gone is marked missing alone, is announced as found gone, and only the first time`() {
        open().use { catalog ->
            collecting(catalog) { sets ->
                val (gone, other) = put(catalog, fotos, "a.jpg", "b.jpg")
                assertEquals(SaveResult.Ok(true), catalog.markFoundGone(gone))
                assertEquals(SaveResult.Ok(false), catalog.markFoundGone(gone))
                assertEquals(SaveResult.Ok(false), catalog.markFoundGone(PhotoId(999)))
                assertEquals("MISSING" to "PRESENT", presenceOf(gone) to presenceOf(other))
                // A check that finds the same file gone has nothing left to say about it.
                assertEquals(emptyList(), ids(catalog.markMissing(drive, findings(listed = setOf(fotos), notFound = setOf(gone)))))
                sets.awaitCount(2)
                assertEquals(listOf(ChangeSet(photosFoundGone = listOf(gone))), sets.drop(1))
            }
        }
    }

    @Test
    fun `missing rows are left out of the library load and keep their place in the stored files`() = runBlocking<Unit> {
        val catalog = open()
        val (a, b) = put(catalog, fotos, "a.jpg", "b.jpg")
        ids(catalog.markMissing(drive, findings(listed = setOf(fotos), notFound = setOf(b))))
        assertEquals(listOf(a), catalog.loadLibrary().photos.map { it.id })
        val stored = catalog.storedFilesIn(drive, fotos).associate { it.id to it.presence }
        assertEquals(mapOf(a to Presence.PRESENT, b to Presence.MISSING), stored)
        catalog.close()
    }
}
