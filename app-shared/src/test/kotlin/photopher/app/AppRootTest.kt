package photopher.app

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import photopher.app.skeleton.StartProblem
import photopher.core.concurrency.AppDispatchers
import photopher.core.place.UnchangedPathKeys
import photopher.core.ports.CatalogIdentity
import photopher.data.AppDirs
import photopher.data.Replacement
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.previews.ThumbStore
import photopher.media.heif.HeicDecoder
import photopher.media.heif.HeifLoadResult
import java.io.IOException
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AppRootTest {
    private val dirs = AppDirs(Paths.get("data"), Paths.get("resources"))
    private val dispatchers = AppDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined)
    private val identity = CatalogIdentity("the-catalog")
    private val catalog = mockk<CatalogDb>(relaxed = true) { every { this@mockk.identity } returns this@AppRootTest.identity }
    private val previews = mockk<ThumbStore>(relaxed = true)
    private val heic = mockk<HeicDecoder>(relaxed = true)
    private val uiScope = CoroutineScope(Job())

    /** Openers that record what they were asked and return the configured results. */
    private inner class FakeOpeners(
        var catalogResult: StoreOpenResult<CatalogDb> = StoreOpenResult.Opened(catalog, Replacement.NONE),
        var previewsResult: StoreOpenResult<ThumbStore> = StoreOpenResult.Opened(previews, Replacement.NONE),
        var heifResult: HeifLoadResult = HeifLoadResult.Loaded(heic),
    ) : RootOpeners {
        val calls = mutableListOf<String>()
        var previewsOpenedFor: CatalogIdentity? = null
        override fun openCatalog(file: Path): StoreOpenResult<CatalogDb> {
            calls += "catalog"
            return catalogResult
        }

        override fun openPreviews(file: Path, catalogIdentity: CatalogIdentity): StoreOpenResult<ThumbStore> {
            calls += "previews"
            previewsOpenedFor = catalogIdentity
            return previewsResult
        }

        override fun loadHeif(nativeDir: Path): HeifLoadResult {
            calls += "heif"
            return heifResult
        }
    }

    private fun root(openers: RootOpeners) = AppRoot(dirs, dispatchers, UnchangedPathKeys, openers)

    @Test
    fun `opens previews with the catalog's identity`() {
        val openers = FakeOpeners()

        assertIs<RootOpenResult.Opened>(root(openers).open(uiScope))

        assertEquals(identity, openers.previewsOpenedFor)
        assertEquals(listOf("catalog", "previews", "heif"), openers.calls)
    }

    @Test
    fun `maps a catalog that won't open to a start problem`() {
        val damaged = FakeOpeners(catalogResult = StoreOpenResult.Damaged(IOException("not a database")))
        assertEquals(RootOpenResult.Failed(StartProblem.CatalogUnusable("not a database")), root(damaged).open(uiScope))

        val failed = FakeOpeners(catalogResult = StoreOpenResult.Failed(IOException("no library")))
        assertEquals(RootOpenResult.Failed(StartProblem.CatalogUnusable("no library")), root(failed).open(uiScope))
    }

    @Test
    fun `maps previews that won't open to a start problem and closes the catalog`() {
        val openers = FakeOpeners(previewsResult = StoreOpenResult.Failed(IOException("locked")))

        assertEquals(RootOpenResult.Failed(StartProblem.PreviewsUnusable("locked")), root(openers).open(uiScope))

        verify(exactly = 1) { catalog.close() }
    }

    @Test
    fun `maps a missing or unloadable HEIC decoder to a start problem and closes both stores`() {
        val missing = Paths.get("resources", "natives", "heif.dll")
        val gone = FakeOpeners(heifResult = HeifLoadResult.FileMissing(missing))
        assertEquals(RootOpenResult.Failed(StartProblem.HeicDecoderUnavailable(missing.toString())), root(gone).open(uiScope))

        val bad = FakeOpeners(heifResult = HeifLoadResult.LoadFailed("bad dll"))
        assertEquals(RootOpenResult.Failed(StartProblem.HeicDecoderUnavailable("bad dll")), root(bad).open(uiScope))

        verify(exactly = 2) { catalog.close() }
        verify(exactly = 2) { previews.close() }
    }

    @Test
    fun `does not open previews or load libheif when the catalog fails`() {
        val openers = FakeOpeners(catalogResult = StoreOpenResult.Failed(IOException("x")))

        root(openers).open(uiScope)

        assertEquals(listOf("catalog"), openers.calls)
    }

    @Test
    fun `closes what it opened only once`() {
        val root = root(FakeOpeners())
        root.open(uiScope)

        root.close()
        root.close()

        verify(exactly = 1) { catalog.close() }
        verify(exactly = 1) { previews.close() }
    }
}
