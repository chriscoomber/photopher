package photopher.data.catalog

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.place.UnchangedPathKeys
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.SaveResult
import photopher.data.location
import photopher.data.opened
import photopher.data.realDispatchers
import photopher.data.record
import java.nio.file.Path
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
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

    private fun idOf(result: SaveResult<PhotoId>) = assertIs<SaveResult.Ok<PhotoId>>(result).value

    @Test
    fun `writing the same location twice keeps one row and its id`() = runBlocking {
        val catalog = open()
        val first = idOf(catalog.putImageAt(location(), record(size = 1)))
        val second = idOf(catalog.putImageAt(location(), record(size = 2)))
        assertEquals(first, second)
        assertEquals(listOf("1"), sql("SELECT COUNT(*) FROM image_file"))
        assertEquals(2L, catalog.image(first)?.record?.fingerprint?.sizeBytes)
        catalog.close()
    }

    @Test
    fun `reads back the details and fingerprint that were written`() = runBlocking {
        val catalog = open()
        val written = record()
        val id = idOf(catalog.putImageAt(location(), written))
        val image = assertNotNull(catalog.image(id))
        assertEquals(written, image.record)
        assertEquals(location(), image.location)
        catalog.close()
    }

    @Test
    fun `reads back a photo with no date, camera or pixel size`() = runBlocking {
        val catalog = open()
        val written = record(takenAt = null, camera = Camera.NOT_RECORDED, pixelSize = null)
        val id = idOf(catalog.putImageAt(location(), written))
        assertEquals(written, catalog.image(id)?.record)
        catalog.close()
    }

    @Test
    fun `treats two names that differ only in non-ASCII case as the same location`() = runBlocking {
        val catalog = open()
        val first = idOf(catalog.putImageAt(location(name = "Ärger.jpg"), record()))
        val second = idOf(catalog.putImageAt(location(name = "ärger.jpg", folder = "c:\\fotos"), record()))
        assertEquals(first, second)
        catalog.close()
    }

    @Test
    fun `keeps the user's choice when a row is written again`() = runBlocking {
        val catalog = open()
        val id = idOf(catalog.putImageAt(location(), record()))
        sql("UPDATE image_file SET user_verdict = 'NOT_PHOTO'")
        catalog.putImageAt(location(), record(size = 5))
        assertEquals(listOf("NOT_PHOTO"), sql("SELECT user_verdict FROM image_file WHERE id = ${id.value}"))
        catalog.close()
    }

    @Test
    fun `returns DiskFull when the database is full and keeps earlier rows`() = runBlocking {
        val catalog = open(mapOf("max_page_count" to "12"))
        val firstId = idOf(catalog.putImageAt(location("first.jpg"), record()))
        var full = false
        var index = 0
        while (!full && index < 5000) {
            val bigName = "x".repeat(2000) + index++ + ".jpg"
            full = catalog.putImageAt(location(bigName), record()) is SaveResult.DiskFull
        }
        assert(full) { "the database never reported being full" }
        assertNotNull(catalog.image(firstId))
        catalog.close()
    }

    @Test
    fun `returns nothing for an unknown id`() = runBlocking {
        val catalog = open()
        assertNull(catalog.image(PhotoId(404)))
        catalog.close()
    }
}
