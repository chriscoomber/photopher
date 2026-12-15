package photopher.app.skeleton

import androidx.compose.ui.graphics.ImageBitmap
import photopher.core.photo.Camera
import java.time.LocalDateTime

/** Why the app could not start. The window shows it, because an installed app has no console. */
sealed interface StartProblem {
    /** The place for the app data folder could not be worked out; [reason] is for the log. */
    data class AppDataNotFound(val reason: String) : StartProblem

    /** The app data folder could not be created (an IOException or SecurityException from creating it). */
    data class AppDataNotWritable(val detail: String) : StartProblem

    /** The folder of files bundled with the app (natives, models, licences) is missing. */
    data object BundledFilesNotFound : StartProblem

    /** The catalog store could not be opened; [detail] is for the log. */
    data class CatalogUnusable(val detail: String) : StartProblem

    /** The preview store could not be opened; [detail] is for the log. */
    data class PreviewsUnusable(val detail: String) : StartProblem

    /** The HEIC libraries did not load; [detail] is for the log. */
    data class HeicDecoderUnavailable(val detail: String) : StartProblem
}

/** Why one sample is not shown. */
sealed interface SampleProblem {
    /** The sample's file is missing from the app. */
    data object NotBundled : SampleProblem

    /** The sample's details could not be read. */
    data object DetailsUnreadable : SampleProblem

    /** The sample's preview could not be made. */
    data object PreviewNotMade : SampleProblem

    /** There was no room in a store. */
    data object DiskFull : SampleProblem

    /** The stores did not give the sample back. */
    data object NotReadBack : SampleProblem

    /** Something unplanned went wrong; [detail] is for the log. */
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

    /** The sample could not be shown, for the reason in [problem]. */
    data class NotShown(override val sample: BundledSample, val problem: SampleProblem) : SampleOutcome
}

/** The skeleton window's state. */
sealed interface SkeletonState {
    /** Start-up or intake is still going. */
    data object Working : SkeletonState

    /** The app could not start; the window shows [problem]. */
    data class StartFailed(val problem: StartProblem) : SkeletonState

    /** [samples] are in [BundledSample] order. */
    data class Done(val samples: List<SampleOutcome>) : SkeletonState
}
