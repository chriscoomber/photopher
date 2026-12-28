package photopher.data.catalog

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.IdentityDetails
import photopher.core.photo.Presence
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.PathKey
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.StoredFile
import photopher.core.photo.PhotoId
import photopher.core.place.UnchangedPathKeys
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.SaveResult
import photopher.data.location
import photopher.data.opened
import photopher.data.realDispatchers
import photopher.data.record
import java.nio.file.Path
import java.time.LocalDateTime
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CatalogDbTest {
    @TempDir
    lateinit var dir: Path

    private val file get() = dir.resolve("catalog.db")

    private fun open(extra: Map<String, String> = emptyMap()) =
        CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers, extra).opened()

    private fun sql(statement: String): List<String?> = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
        val statementObject = connection.createStatement()
        if (statement.trimStart().startsWith("SELECT", ignoreCase = true)) {
            val rows = mutableListOf<String?>()
            statementObject.executeQuery(statement).use { while (it.next()) rows += it.getString(1) }
            rows
        } else {
            statementObject.executeUpdate(statement)
            emptyList()
        }
    }

    /** One photo written on its own: its own folder is the start of the chain. */
    private suspend fun CatalogDb.putOne(location: photopher.core.place.ImageLocation, record: photopher.core.ports.ImageRecord): SaveResult<PhotoId> =
        when (val result = putImagesAt(location.folderPath, listOf(ImageAtLocation(location, record)))) {
            is SaveResult.Ok -> SaveResult.Ok(result.value.single())
            SaveResult.DiskFull -> SaveResult.DiskFull
        }

    private fun idOf(result: SaveResult<PhotoId>) = assertIs<SaveResult.Ok<PhotoId>>(result).value

    @Test
    fun `writing the same location twice keeps one row and its id`() = runBlocking<Unit> {
        val catalog = open()
        val first = idOf(catalog.putOne(location(), record(size = 1)))
        val second = idOf(catalog.putOne(location(), record(size = 2)))
        assertEquals(first, second)
        assertEquals(listOf("1"), sql("SELECT COUNT(*) FROM image_file"))
        assertEquals(2L, catalog.image(first)?.record?.fingerprint?.sizeBytes)
        catalog.close()
    }

    @Test
    fun `reads back the details and fingerprint that were written`() = runBlocking<Unit> {
        val catalog = open()
        val written = record()
        val id = idOf(catalog.putOne(location(), written))
        val image = assertNotNull(catalog.image(id))
        assertEquals(written, image.record)
        assertEquals(location(), image.location)
        catalog.close()
    }

    @Test
    fun `reads back a photo with no date, camera or pixel size`() = runBlocking<Unit> {
        val catalog = open()
        val written = record(takenAt = null, camera = Camera.NOT_RECORDED, pixelSize = null)
        val id = idOf(catalog.putOne(location(), written))
        assertEquals(written, catalog.image(id)?.record)
        catalog.close()
    }

    @Test
    fun `treats two names that differ only in non-ASCII case as the same location`() = runBlocking<Unit> {
        val catalog = open()
        val first = idOf(catalog.putOne(location(name = "Ärger.jpg"), record()))
        val second = idOf(catalog.putOne(location(name = "ärger.jpg", folder = "c:\\fotos"), record()))
        assertEquals(first, second)
        catalog.close()
    }

    @Test
    fun `keeps the user's choice when a row is written again`() = runBlocking<Unit> {
        val catalog = open()
        val id = idOf(catalog.putOne(location(), record()))
        sql("UPDATE image_file SET user_verdict = 'NOT_PHOTO'")
        catalog.putOne(location(), record(size = 5))
        assertEquals(listOf("NOT_PHOTO"), sql("SELECT user_verdict FROM image_file WHERE id = ${id.value}"))
        catalog.close()
    }

    @Test
    fun `returns DiskFull when the database is full and keeps earlier rows`() = runBlocking<Unit> {
        val catalog = open(mapOf("max_page_count" to "40"))
        val firstId = idOf(catalog.putOne(location("first.jpg"), record()))
        var full = false
        var index = 0
        while (!full && index < 5000) {
            val bigName = "x".repeat(2000) + index++ + ".jpg"
            full = catalog.putOne(location(bigName), record()) is SaveResult.DiskFull
        }
        assert(full) { "the database never reported being full" }
        assertNotNull(catalog.image(firstId))
        catalog.close()
    }

    @Test
    fun `returns nothing for an unknown id`() = runBlocking<Unit> {
        val catalog = open()
        assertNull(catalog.image(PhotoId(404)))
        catalog.close()
    }

    private fun items(count: Int, folder: String = "C:\\Fotos", size: Long = 1) =
        (1..count).map { ImageAtLocation(location("p$it.jpg", folder), record(size = size)) }

    private fun idsOf(result: SaveResult<List<PhotoId>>) = assertIs<SaveResult.Ok<List<PhotoId>>>(result).value

    @Test
    fun `a batch write gives each row's photo ID in order`() = runBlocking<Unit> {
        val catalog = open()
        val ids = idsOf(catalog.putImagesAt("C:\\Fotos", items(5)))
        assertEquals(5, ids.toSet().size)
        ids.forEachIndexed { index, id -> assertEquals("p${index + 1}.jpg", catalog.image(id)?.location?.fileName) }
        catalog.close()
    }

    @Test
    fun `a batch write updates an existing row in place and keeps its ID`() = runBlocking<Unit> {
        val catalog = open()
        val first = idsOf(catalog.putImagesAt("C:\\Fotos", items(3, size = 1)))
        val second = idsOf(catalog.putImagesAt("C:\\Fotos", items(3, size = 2)))
        assertEquals(first, second)
        assertEquals(2L, catalog.image(first[0])?.record?.fingerprint?.sizeBytes)
        assertEquals(listOf("3"), sql("SELECT COUNT(*) FROM image_file"))
        catalog.close()
    }

    @Test
    fun `a batch write on a full disk changes nothing`() = runBlocking<Unit> {
        val catalog = open(mapOf("max_page_count" to "40"))
        val bigBatch = (1..200).map { ImageAtLocation(location("x".repeat(2000) + it + ".jpg"), record()) }
        assertEquals(SaveResult.DiskFull, catalog.putImagesAt("C:\\Fotos", bigBatch))
        assertEquals(listOf("0"), sql("SELECT COUNT(*) FROM image_file"))
        catalog.close()
    }

    @Test
    fun `the stored files of a folder give each row's ID, name key, fingerprint, presence, identity and verdict`() = runBlocking<Unit> {
        val catalog = open()
        val ids = idsOf(catalog.putImagesAt("C:\\Fotos", items(2, size = 77)))
        val stored = catalog.storedFilesIn(DriveIdentity("drive-1"), "C:\\Fotos")
        val identity = IdentityDetails(LocalDateTime.of(2021, 6, 15, 14, 30, 0), "Photopher", "Fixture One")
        assertEquals(
            setOf(
                StoredFile(ids[0], PathKey("P1.JPG"), Fingerprint(77, 99), Presence.PRESENT, identity, Verdict.PHOTO),
                StoredFile(ids[1], PathKey("P2.JPG"), Fingerprint(77, 99), Presence.PRESENT, identity, Verdict.PHOTO),
            ),
            stored.toSet(),
        )
        catalog.close()
    }

    @Test
    fun `the stored files of a folder are found whatever the case of the folder path given`() = runBlocking<Unit> {
        val catalog = open()
        catalog.putImagesAt("C:\\Fotos", items(2))
        assertEquals(2, catalog.storedFilesIn(DriveIdentity("drive-1"), "c:\\FOTOS").size)
        catalog.close()
    }

    @Test
    fun `the stored files of an unknown folder are none`() = runBlocking<Unit> {
        val catalog = open()
        catalog.putImagesAt("C:\\Fotos", items(2))
        assertEquals(emptyList(), catalog.storedFilesIn(DriveIdentity("drive-1"), "C:\\Elsewhere"))
        catalog.close()
    }

    @Test
    fun `the stored files of a folder on another drive are not included`() = runBlocking<Unit> {
        val catalog = open()
        catalog.putImagesAt("C:\\Fotos", items(2))
        assertEquals(emptyList(), catalog.storedFilesIn(DriveIdentity("drive-2"), "C:\\Fotos"))
        catalog.close()
    }

    @Test
    fun `quick check of a healthy catalog is ok`() = runBlocking<Unit> {
        val catalog = open()
        catalog.putImagesAt("C:\\Fotos", items(20))
        assertEquals(QuickCheckResult.Ok, catalog.quickCheck())
        catalog.close()
    }

    @Test
    fun `quick check of a catalog with overwritten pages reports problems`() = runBlocking<Unit> {
        val catalog = open()
        catalog.putImagesAt("C:\\Fotos", (1..400).map { ImageAtLocation(location("p$it.jpg", "C:\\Fotos\\$it"), record()) })
        catalog.close()
        // Closing the last connection folds the write-ahead log into the file; overwrite pages after the first.
        java.io.RandomAccessFile(file.toFile(), "rw").use { raw ->
            val pageSize = 4096L
            val pages = raw.length() / pageSize
            val noise = ByteArray(pageSize.toInt()) { (it * 31 + 7).toByte() }
            for (page in 2 until pages) {
                raw.seek(page * pageSize)
                raw.write(noise)
            }
        }
        val reopened = CatalogDb.open(file, UpperCaseUtf16PathKeys, realDispatchers).let {
            (it as? photopher.data.StoreOpenResult.Opened)?.store
        }
        // The first page (header and store_meta) is intact, so it opens; the check then finds the damage.
        val result = assertNotNull(reopened).quickCheck()
        assertIs<QuickCheckResult.Problems>(result)
        reopened.close()
    }

    @Test
    fun `a compact copy opens with the same rows`() = runBlocking<Unit> {
        val catalog = open()
        catalog.putImagesAt("C:\\Fotos", items(10))
        val copy = dir.resolve("copy.db")
        assertEquals(SaveResult.Ok(Unit), catalog.compactCopy(copy))
        catalog.close()
        val copied = CatalogDb.open(copy, UpperCaseUtf16PathKeys, realDispatchers).opened()
        assertEquals(10, copied.storedFilesIn(DriveIdentity("drive-1"), "C:\\Fotos").size)
        copied.close()
    }

    @Test
    fun `a compact copy refuses a target that exists`() = runBlocking<Unit> {
        val catalog = open()
        val existing = dir.resolve("copy.db")
        java.nio.file.Files.writeString(existing, "x")
        assertFailsWith<IllegalArgumentException> { catalog.compactCopy(existing) }
        catalog.close()
    }
}
