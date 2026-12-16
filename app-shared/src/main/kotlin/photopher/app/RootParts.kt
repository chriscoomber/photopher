package photopher.app

import photopher.app.skeleton.StartProblem
import photopher.data.AppDirs
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.previews.ThumbStore
import photopher.media.heif.HeicDecoder
import photopher.media.heif.HeifLoadResult

/** What [RootParts.open] made. */
sealed interface RootPartsResult {
    /** Everything opened. */
    data class Opened(val parts: RootParts) : RootPartsResult

    /** Something could not be opened (what was opened is already closed); the window shows [problem]. */
    data class Failed(val problem: StartProblem) : RootPartsResult
}

/**
 * The opened stores and the HEIC decoder: the parts both the skeleton and the scan are built from.
 * Closes each store once, previews before the catalog. Not thread-safe: open and close from the
 * start-up thread, one after the other.
 */
class RootParts(val catalog: CatalogDb, val previews: ThumbStore, val heic: HeicDecoder) : AutoCloseable {
    private var closed = false

    /** Closes the previews, then the catalog; a second call does nothing. */
    override fun close() {
        if (closed) return
        closed = true
        previews.close()
        catalog.close()
    }

    companion object {
        /**
         * Opens `catalog.db`, then `previews.db` with the catalog's identity (so the catalog always goes
         * first), then loads libheif. Blocking. A failure closes whatever was already opened and returns
         * the problem.
         */
        fun open(dirs: AppDirs, openers: RootOpeners): RootPartsResult {
            val catalog = when (val result = openers.openCatalog(dirs.catalogFile)) {
                is StoreOpenResult.Opened -> result.store
                is StoreOpenResult.Damaged -> return failed(StartProblem.CatalogUnusable(describe(result.cause)))
                is StoreOpenResult.Failed -> return failed(StartProblem.CatalogUnusable(describe(result.cause)))
            }
            val previews = when (val result = openers.openPreviews(dirs.previewFile, catalog.identity)) {
                is StoreOpenResult.Opened -> result.store
                is StoreOpenResult.Damaged -> return failed(StartProblem.PreviewsUnusable(describe(result.cause)), catalog)
                is StoreOpenResult.Failed -> return failed(StartProblem.PreviewsUnusable(describe(result.cause)), catalog)
            }
            val heic = when (val result = openers.loadHeif(dirs.nativeDir)) {
                is HeifLoadResult.Loaded -> result.decoder
                is HeifLoadResult.FileMissing -> return failed(StartProblem.HeicDecoderUnavailable(result.file.toString()), catalog, previews)
                is HeifLoadResult.LoadFailed -> return failed(StartProblem.HeicDecoderUnavailable(result.reason), catalog, previews)
            }
            return RootPartsResult.Opened(RootParts(catalog, previews, heic))
        }

        private fun failed(problem: StartProblem, catalog: CatalogDb? = null, previews: ThumbStore? = null): RootPartsResult.Failed {
            previews?.close()
            catalog?.close()
            return RootPartsResult.Failed(problem)
        }

        private fun describe(cause: Exception) = cause.message ?: cause::class.java.simpleName
    }
}
