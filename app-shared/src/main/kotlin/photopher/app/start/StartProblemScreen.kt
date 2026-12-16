package photopher.app.start

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import photopher.ui.kit.KitText
import photopher.ui.kit.PlainBackground
import photopher.ui.kit.TextKind
import photopher.ui.strings.Res
import photopher.ui.strings.start_app_data
import photopher.ui.strings.start_app_data_not_writable
import photopher.ui.strings.start_bundled_files
import photopher.ui.strings.start_catalog
import photopher.ui.strings.start_failed
import photopher.ui.strings.start_heic
import photopher.ui.strings.start_photos_safe
import photopher.ui.strings.start_previews
import photopher.ui.theme.Theme

/**
 * The plain-words reason for [this] problem, which the start-problem window puts into its first line. The
 * technical detail (a path, an exception message) is never part of it; it goes to the error output only.
 * Interim wording: the final texts come with the feature that words every message.
 */
fun StartProblem.reason(): StringResource = when (this) {
    is StartProblem.AppDataNotFound -> Res.string.start_app_data
    is StartProblem.AppDataNotWritable -> Res.string.start_app_data_not_writable
    StartProblem.BundledFilesNotFound -> Res.string.start_bundled_files
    is StartProblem.CatalogUnusable -> Res.string.start_catalog
    is StartProblem.PreviewsUnusable -> Res.string.start_previews
    is StartProblem.HeicDecoderUnavailable -> Res.string.start_heic
}

/**
 * The window shown instead of the app when it can't start: why, in plain words, and that the user's photos
 * were not touched. No controls; the window's close button closes it.
 */
@Composable
fun StartProblemScreen(problem: StartProblem) {
    val spacing = Theme.spacing
    PlainBackground {
        Column(Modifier.padding(spacing.s5)) {
            KitText(stringResource(Res.string.start_failed, stringResource(problem.reason())), TextKind.BODY)
            KitText(stringResource(Res.string.start_photos_safe), TextKind.BODY, modifier = Modifier.padding(top = spacing.s2))
        }
    }
}
