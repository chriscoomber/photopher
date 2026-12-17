package photopher.data.store

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import photopher.core.photo.Fingerprint
import photopher.core.photo.PhotoId
import photopher.core.place.LocationKey
import photopher.core.ports.StoredPreview
import photopher.data.Replacement
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.opened
import photopher.data.previews.ThumbStore
import photopher.data.realDispatchers
import java.nio.file.Path
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class StoreIdentityTest {
    @TempDir
    lateinit var dir: Path

    private val catalogFile get() = dir.resolve("catalog.db")
    private val previewFile get() = dir.resolve("previews.db")
    private val preview = StoredPreview(PhotoId(1), LocationKey("k"), Fingerprint(1, 2), byteArrayOf(1, 2, 3))

    private fun openCatalog() = CatalogDb.open(catalogFile, photopher.core.place.UnchangedPathKeys, realDispatchers)

    private fun setCatalogGeneration(generation: Int) =
        DriverManager.getConnection("jdbc:sqlite:$catalogFile").use {
            it.createStatement().executeUpdate("UPDATE store_meta SET generation = $generation")
        }

    @Test
    fun `records a new catalog identity when the catalog is created`() {
        val first = openCatalog().opened()
        val second = CatalogDb.open(dir.resolve("other.db"), photopher.core.place.UnchangedPathKeys, realDispatchers).opened()
        assertNotEquals(first.identity, second.identity)
        first.close(); second.close()
    }

    @Test
    fun `keeps the catalog identity when reopened`() {
        val first = openCatalog().opened()
        val identity = first.identity
        first.close()
        val second = openCatalog().opened()
        assertEquals(identity, second.identity)
        second.close()
    }

    @Test
    fun `gives a replaced catalog a new identity`() {
        val first = openCatalog().opened()
        val identity = first.identity
        first.close()
        setCatalogGeneration(99)
        val result = openCatalog()
        assertEquals(Replacement.OTHER_GENERATION, assertIs<StoreOpenResult.Opened<CatalogDb>>(result).replacement)
        assertNotEquals(identity, result.opened().identity)
        result.opened().close()
    }

    @Test
    fun `keeps previews filled for this catalog`() = runBlocking<Unit> {
        val catalog = openCatalog().opened()
        ThumbStore.open(previewFile, catalog.identity, realDispatchers).opened().apply { put(preview); close() }
        val again = ThumbStore.open(previewFile, catalog.identity, realDispatchers)
        assertEquals(Replacement.NONE, assertIs<StoreOpenResult.Opened<ThumbStore>>(again).replacement)
        assertEquals(preview, again.opened().get(PhotoId(1)))
        again.opened().close(); catalog.close()
    }

    @Test
    fun `empties the previews when the catalog was replaced`() = runBlocking<Unit> {
        val catalog = openCatalog().opened()
        ThumbStore.open(previewFile, catalog.identity, realDispatchers).opened().apply { put(preview); close() }
        catalog.close()
        setCatalogGeneration(99)
        val replaced = openCatalog().opened()
        val previews = ThumbStore.open(previewFile, replaced.identity, realDispatchers)
        assertEquals(Replacement.OTHER_CATALOG, assertIs<StoreOpenResult.Opened<ThumbStore>>(previews).replacement)
        assertNull(previews.opened().get(PhotoId(1)))
        previews.opened().close(); replaced.close()
    }

    @Test
    fun `a previews generation change empties only the previews`() = runBlocking<Unit> {
        val catalog = openCatalog().opened()
        catalog.putImagesAt(
            "C:\\Fotos",
            listOf(photopher.core.ports.ImageAtLocation(photopher.data.location(), photopher.data.record())),
        )
        ThumbStore.open(previewFile, catalog.identity, realDispatchers).opened().apply { put(preview); close() }
        // Another generation of the preview store: the file is built by a store that claims generation 2.
        val older = DevelopmentStoreFile(
            previewFile, 2, IdentityRule.FilledFor(catalog.identity),
            photopher.data.previews.db.PreviewDatabase.Schema, storeConnectionProperties(),
        ).open()
        assertEquals(Replacement.OTHER_GENERATION, assertIs<StoreOpenResult.Opened<OpenedStoreFile>>(older).replacement)
        older.opened().driver.close()
        val previews = ThumbStore.open(previewFile, catalog.identity, realDispatchers)
        assertEquals(Replacement.OTHER_GENERATION, assertIs<StoreOpenResult.Opened<ThumbStore>>(previews).replacement)
        assertNull(previews.opened().get(PhotoId(1)))
        previews.opened().close()
        val identity = catalog.identity
        catalog.close()
        val reopened = openCatalog()
        assertEquals(Replacement.NONE, assertIs<StoreOpenResult.Opened<CatalogDb>>(reopened).replacement)
        assertEquals(identity, reopened.opened().identity)
        assertContentEquals(listOf(true), listOf(reopened.opened().image(PhotoId(1)) != null))
        reopened.opened().close()
    }
}
