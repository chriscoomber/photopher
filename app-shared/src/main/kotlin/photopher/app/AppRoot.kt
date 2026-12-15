package photopher.app

import kotlinx.coroutines.CoroutineScope
import photopher.app.skeleton.ClasspathResources
import photopher.app.skeleton.SampleIntake
import photopher.app.skeleton.SampleReadBack
import photopher.app.skeleton.SkeletonStateHolder
import photopher.app.skeleton.SkiaPreviewBitmaps
import photopher.app.skeleton.StartProblem
import photopher.core.concurrency.AppDispatchers
import photopher.core.place.PathKeyPolicy
import photopher.data.AppDirs
import photopher.data.StoreOpenResult
import photopher.data.catalog.CatalogDb
import photopher.data.previews.ThumbStore
import photopher.media.decode.PictureDecoder
import photopher.media.heif.HeifLoadResult
import photopher.media.metadata.ExifMetadataReader
import photopher.media.thumb.PreviewMaker

/** What [AppRoot.open] made. */
sealed interface RootOpenResult {
    /** Everything opened; [skeleton] is ready to start. */
    data class Opened(val skeleton: SkeletonStateHolder) : RootOpenResult

    /** Something could not be opened; the window shows [problem]. */
    data class Failed(val problem: StartProblem) : RootOpenResult
}

/**
 * The start-up wiring of the skeleton: the only place that knows the concrete classes.
 *
 * [open] and [close] are meant for the start-up thread, one after the other (no concurrent use).
 */
class AppRoot(
    private val dirs: AppDirs,
    private val dispatchers: AppDispatchers,
    private val pathKeys: PathKeyPolicy,
    private val openers: RootOpeners,
) : AutoCloseable {
    private var catalog: CatalogDb? = null
    private var previews: ThumbStore? = null

    /**
     * Opens `catalog.db`, then `previews.db` with the catalog's identity (so the catalog always
     * goes first), then loads libheif, then builds the skeleton. Blocking. A failure closes
     * whatever was already opened and returns the problem.
     */
    fun open(uiScope: CoroutineScope): RootOpenResult {
        val catalogDb = when (val result = openers.openCatalog(dirs.catalogFile)) {
            is StoreOpenResult.Opened -> result.store
            is StoreOpenResult.Damaged -> return failed(StartProblem.CatalogUnusable(describe(result.cause)))
            is StoreOpenResult.Failed -> return failed(StartProblem.CatalogUnusable(describe(result.cause)))
        }
        catalog = catalogDb
        val thumbStore = when (val result = openers.openPreviews(dirs.previewFile, catalogDb.identity)) {
            is StoreOpenResult.Opened -> result.store
            is StoreOpenResult.Damaged -> return failed(StartProblem.PreviewsUnusable(describe(result.cause)))
            is StoreOpenResult.Failed -> return failed(StartProblem.PreviewsUnusable(describe(result.cause)))
        }
        previews = thumbStore
        val heic = when (val result = openers.loadHeif(dirs.nativeDir)) {
            is HeifLoadResult.Loaded -> result.decoder
            is HeifLoadResult.FileMissing -> return failed(StartProblem.HeicDecoderUnavailable(result.file.toString()))
            is HeifLoadResult.LoadFailed -> return failed(StartProblem.HeicDecoderUnavailable(result.reason))
        }
        val cpu = dispatchers.cpu
        val previewMaker = PreviewMaker(PictureDecoder(heic, cpu), thumbStore, cpu)
        val intake = SampleIntake(ClasspathResources(dispatchers.io)::read, ExifMetadataReader(cpu), catalogDb, previewMaker, pathKeys)
        val readBack = SampleReadBack(catalogDb, thumbStore, SkiaPreviewBitmaps(cpu))
        return RootOpenResult.Opened(SkeletonStateHolder(intake, readBack, uiScope))
    }

    /** Closes whatever is open, once; a second call does nothing. */
    override fun close() {
        previews?.close()
        previews = null
        catalog?.close()
        catalog = null
    }

    private fun failed(problem: StartProblem): RootOpenResult.Failed {
        close()
        return RootOpenResult.Failed(problem)
    }

    private fun describe(cause: Exception) = cause.message ?: cause::class.java.simpleName
}
