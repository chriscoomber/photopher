package photopher.app

import photopher.core.concurrency.AppDispatchers
import photopher.core.place.PathKeyPolicy
import photopher.core.ports.CatalogIdentity
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.previews.ThumbStore
import photopher.media.heif.HeifLoadResult
import photopher.media.heif.LibheifLoader
import java.nio.file.Path

/**
 * The concrete store and decoder openings [AppRoot] uses, injected so tests can make each one
 * fail. Production: [ProductionOpeners]. All three block.
 */
interface RootOpeners {
    /** Opens (or creates) the catalog store at [file]. */
    fun openCatalog(file: Path): StoreOpenResult<CatalogDb>
    /** Opens (or creates) the preview store at [file], filled for the catalog with [catalogIdentity]. */
    fun openPreviews(file: Path, catalogIdentity: CatalogIdentity): StoreOpenResult<ThumbStore>
    /** Loads the HEIC libraries from [nativeDir]. */
    fun loadHeif(nativeDir: Path): HeifLoadResult
}

/** The real openings: the SQLite stores and libheif from the natives folder. */
class ProductionOpeners(
    private val pathKeys: PathKeyPolicy,
    private val dispatchers: AppDispatchers,
) : RootOpeners {
    override fun openCatalog(file: Path): StoreOpenResult<CatalogDb> = CatalogDb.open(file, pathKeys, dispatchers)

    override fun openPreviews(file: Path, catalogIdentity: CatalogIdentity): StoreOpenResult<ThumbStore> =
        ThumbStore.open(file, catalogIdentity, dispatchers)

    override fun loadHeif(nativeDir: Path): HeifLoadResult = LibheifLoader().load(nativeDir)
}
