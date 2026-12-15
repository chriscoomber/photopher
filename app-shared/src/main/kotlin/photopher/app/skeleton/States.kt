package photopher.app.skeleton

import androidx.compose.ui.graphics.ImageBitmap
import photopher.core.photo.Camera
import java.time.LocalDateTime

/** Why the app could not start. The window shows it, because an installed app has no console. */
sealed interface StartProblem {
    data class AppDataNotFound(val reason: String) : StartProblem

    /** The app data folder could not be created (an IOException or SecurityException from creating it). */
    data class AppDataNotWritable(val detail: String) : StartProblem

    data object BundledFilesNotFound : StartProblem
    data class CatalogUnusable(val detail: String) : StartProblem
    data class PreviewsUnusable(val detail: String) : StartProblem
    data class HeicDecoderUnavailable(val detail: String) : StartProblem
}

/** Why one sample is not shown. */
sealed interface SampleProblem {
    data object NotBundled : SampleProblem
    data object DetailsUnreadable : SampleProblem
    data object PreviewNotMade : SampleProblem
    data object DiskFull : SampleProblem
    data object NotReadBack : SampleProblem
    data class Unexpected(val detail: String) : SampleProblem
}

/** What the window shows for one sample. */
sealed interface SampleOutcome {
    val sample: BundledSample

    /** Everything here was read back from the stores, never taken from the intake's values. */
    data class Shown(
        override val sample: BundledSample,
        val preview: ImageBitmap,
        val takenAt: LocalDateTime?,
        val camera: Camera,
    ) : SampleOutcome

    data class NotShown(override val sample: BundledSample, val problem: SampleProblem) : SampleOutcome
}

/** The skeleton window's state. */
sealed interface SkeletonState {
    data object Working : SkeletonState
    data class StartFailed(val problem: StartProblem) : SkeletonState

    /** [samples] are in [BundledSample] order. */
    data class Done(val samples: List<SampleOutcome>) : SkeletonState
}
