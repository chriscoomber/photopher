package photopher.app.skeleton

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import photopher.ui.strings.Res
import photopher.ui.strings.skeleton_camera
import photopher.ui.strings.skeleton_camera_none
import photopher.ui.strings.skeleton_not_shown
import photopher.ui.strings.skeleton_problem_disk_full
import photopher.ui.strings.skeleton_problem_not_bundled
import photopher.ui.strings.skeleton_problem_not_read_back
import photopher.ui.strings.skeleton_problem_details
import photopher.ui.strings.skeleton_problem_preview
import photopher.ui.strings.skeleton_problem_unexpected
import photopher.ui.strings.skeleton_sample_heic
import photopher.ui.strings.skeleton_sample_jpeg
import photopher.ui.strings.skeleton_start_app_data
import photopher.ui.strings.skeleton_start_app_data_not_writable
import photopher.ui.strings.skeleton_start_bundled_files
import photopher.ui.strings.skeleton_start_catalog
import photopher.ui.strings.skeleton_start_failed
import photopher.ui.strings.skeleton_start_heic
import photopher.ui.strings.skeleton_start_previews
import photopher.ui.strings.skeleton_taken
import photopher.ui.strings.skeleton_taken_none
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The temporary skeleton window: a pure function of [state], on Foundation only (no theme yet).
 * Plain and technical on purpose: it is seen only by the developer and goes with the first real screen.
 */
@Composable
fun SkeletonScreen(state: SkeletonState) {
    when (state) {
        SkeletonState.Working -> Unit
        is SkeletonState.StartFailed ->
            BasicText(stringResource(Res.string.skeleton_start_failed, startProblemText(state.problem)))
        is SkeletonState.Done -> Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            state.samples.forEach { SampleColumn(it) }
        }
    }
}

@Composable
private fun SampleColumn(outcome: SampleOutcome) {
    val caption = stringResource(
        when (outcome.sample) {
            BundledSample.JPEG -> Res.string.skeleton_sample_jpeg
            BundledSample.HEIC -> Res.string.skeleton_sample_heic
        },
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText(caption)
        when (outcome) {
            is SampleOutcome.Shown -> {
                Image(outcome.preview, contentDescription = caption, modifier = Modifier.size(240.dp))
                BasicText(takenText(outcome.takenAt))
                BasicText(cameraLabel(outcome.camera)?.let { stringResource(Res.string.skeleton_camera, it) }
                    ?: stringResource(Res.string.skeleton_camera_none))
            }
            is SampleOutcome.NotShown ->
                BasicText(stringResource(Res.string.skeleton_not_shown, sampleProblemText(outcome.problem)))
        }
    }
}

@Composable
private fun takenText(takenAt: LocalDateTime?): String =
    if (takenAt == null) stringResource(Res.string.skeleton_taken_none)
    else stringResource(
        Res.string.skeleton_taken,
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(Locale.getDefault()).format(takenAt),
    )

@Composable
private fun sampleProblemText(problem: SampleProblem): String = when (problem) {
    SampleProblem.NotBundled -> stringResource(Res.string.skeleton_problem_not_bundled)
    SampleProblem.DetailsUnreadable -> stringResource(Res.string.skeleton_problem_details)
    SampleProblem.PreviewNotMade -> stringResource(Res.string.skeleton_problem_preview)
    SampleProblem.DiskFull -> stringResource(Res.string.skeleton_problem_disk_full)
    SampleProblem.NotReadBack -> stringResource(Res.string.skeleton_problem_not_read_back)
    is SampleProblem.Unexpected -> stringResource(Res.string.skeleton_problem_unexpected, problem.detail)
}

@Composable
private fun startProblemText(problem: StartProblem): String = when (problem) {
    is StartProblem.AppDataNotFound -> stringResource(Res.string.skeleton_start_app_data, problem.reason)
    is StartProblem.AppDataNotWritable -> stringResource(Res.string.skeleton_start_app_data_not_writable, problem.detail)
    StartProblem.BundledFilesNotFound -> stringResource(Res.string.skeleton_start_bundled_files)
    is StartProblem.CatalogUnusable -> stringResource(Res.string.skeleton_start_catalog, problem.detail)
    is StartProblem.PreviewsUnusable -> stringResource(Res.string.skeleton_start_previews, problem.detail)
    is StartProblem.HeicDecoderUnavailable -> stringResource(Res.string.skeleton_start_heic, problem.detail)
}
