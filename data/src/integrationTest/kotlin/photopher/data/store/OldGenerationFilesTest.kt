package photopher.data.store

import org.junit.jupiter.api.io.TempDir
import photopher.core.place.UnchangedPathKeys
import photopher.data.Replacement
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.previews.ThumbStore
import photopher.data.realDispatchers
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Store files written by the previous feature's build (catalog generation 1), checked in under
 * `resources/oldgeneration`. See `resources/oldgeneration/README.txt` for how they were made.
 */
class OldGenerationFilesTest {
    @TempDir
    lateinit var dir: Path

    private fun copyOldFiles() = listOf("catalog.db", "previews.db").forEach {
        OldGenerationFilesTest::class.java.getResourceAsStream("/oldgeneration/$it")!!.use { input ->
            Files.copy(input, dir.resolve(it))
        }
    }

    @Test
    fun `replaces the old catalog and its previews on the first start`() {
        copyOldFiles()

        val catalog = assertIs<StoreOpenResult.Opened<CatalogDb>>(CatalogDb.open(dir.resolve("catalog.db"), UnchangedPathKeys, realDispatchers))
        assertEquals(Replacement.OTHER_GENERATION, catalog.replacement)

        val previews = assertIs<StoreOpenResult.Opened<ThumbStore>>(ThumbStore.open(dir.resolve("previews.db"), catalog.store.identity, realDispatchers))
        assertEquals(Replacement.OTHER_CATALOG, previews.replacement)

        previews.store.close()
        catalog.store.close()
    }
}
