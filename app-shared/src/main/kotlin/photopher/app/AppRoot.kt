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
import photopher.media.decode.PictureDecoder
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
    private var parts: RootParts? = null

    /**
     * Opens the stores and libheif (see [RootParts.open]), then builds the skeleton. Blocking. A failure
     * closes whatever was already opened and returns the problem.
     */
    fun open(uiScope: CoroutineScope): RootOpenResult {
        val opened = when (val result = RootParts.open(dirs, openers)) {
            is RootPartsResult.Opened -> result.parts
            is RootPartsResult.Failed -> return RootOpenResult.Failed(result.problem)
        }
        parts = opened
        val cpu = dispatchers.cpu
        val previewMaker = PreviewMaker(PictureDecoder(opened.heic, cpu), opened.previews, cpu)
        val intake = SampleIntake(ClasspathResources(dispatchers.io)::read, ExifMetadataReader(cpu), opened.catalog, previewMaker, pathKeys)
        val readBack = SampleReadBack(opened.catalog, opened.previews, SkiaPreviewBitmaps(cpu))
        return RootOpenResult.Opened(SkeletonStateHolder(intake, readBack, uiScope))
    }

    /** Closes whatever is open, once; a second call does nothing. */
    override fun close() {
        parts?.close()
        parts = null
    }
}
