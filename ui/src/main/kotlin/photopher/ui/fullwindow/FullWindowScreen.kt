package photopher.ui.fullwindow

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import photopher.ui.kit.BulletList
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DialogFocus
import photopher.ui.kit.DialogFrame
import photopher.ui.kit.EndNoticeCard
import photopher.ui.kit.ExplanationHost
import photopher.ui.kit.FullWindowFrame
import photopher.ui.kit.KitButton
import photopher.ui.kit.KitText
import photopher.ui.kit.PhotoArea
import photopher.ui.kit.StepButton
import photopher.ui.kit.TextKind
import photopher.ui.kit.focusOnOpen
import photopher.ui.photo.PhotoScreen
import photopher.ui.photo.PhotoViewState
import photopher.ui.photo.PictureView
import photopher.ui.photo.areaContent
import photopher.ui.strings.Emphasis
import photopher.ui.strings.Res
import photopher.ui.strings.dialog_ok
import photopher.ui.strings.first_photo
import photopher.ui.strings.full_window
import photopher.ui.strings.full_window_dont_explain_again
import photopher.ui.strings.full_window_explanation
import photopher.ui.strings.full_window_leaving
import photopher.ui.strings.full_window_next_photo
import photopher.ui.strings.full_window_photo_before
import photopher.ui.strings.full_window_stepping
import photopher.ui.strings.full_window_to_leave
import photopher.ui.strings.last_photo
import photopher.ui.strings.leave_full_window
import photopher.ui.strings.message_ok
import photopher.ui.strings.next
import photopher.ui.strings.only_photo
import photopher.ui.strings.previous
import photopher.ui.theme.Theme

/** The test tag of the explanation's **Don't show this again**. */
const val DONT_EXPLAIN_AGAIN_TAG = "dontExplainAgain"

/** The open explanation, for the window's rules about keys in dialogs. */
data object FullWindowExplanation

/**
 * Full window mode, in place of everything else in the window: the photo open in [photoView], the way out, **Previous**
 * and **Next** while the pointer is at that edge, and the explanation or the end notice of [state]. The explanation has the
 * keyboard while it is open, as a dialog does, and [dialogFocus] follows it. Other keys are the window's.
 */
@Composable
fun FullWindowScreen(state: FullWindowState, photoView: PhotoViewState, dialogFocus: DialogFocus) {
    val shown by photoView.screen.collectAsState()
    val explaining by state.explaining.collectAsState()
    val notice by state.notice.collectAsState()
    val scope = rememberCoroutineScope()
    val hideAfter = Theme.motion.slideOutDelayMillis.toLong()
    val edges = remember(scope, hideAfter) { EdgeControlsState(scope, hideAfter) }
    val shownEdges by edges.shown.collectAsState()
    FullWindowFrame(
        leave = stringResource(Res.string.leave_full_window),
        onLeave = state::leave,
        previous = StepButton(stringResource(Res.string.previous), shown?.canGoPrevious == true, state::previousByClick),
        next = StepButton(stringResource(Res.string.next), shown?.canGoNext == true, state::nextByClick),
        edges = shownEdges,
        onPointerAt = edges::pointerAt,
        onClick = state::dismissNotice,
        photo = { shown?.let { FullWindowPhoto(it) } },
    ) {
        if (explaining) ExplanationHost(dialogFocus) { Explanation(state) }
        notice?.let { EndNoticeCard(stringResource(wordsOf(it)), stringResource(Res.string.message_ok), state::dismissNotice) }
    }
}

/**
 * The photo, or the box in its place. The white "Loading…" box waits a moment: most photos are there before that, and on the
 * dark stage it would flash at each step.
 */
@Composable
private fun FullWindowPhoto(shown: PhotoScreen) {
    if (shown.picture == PictureView.Loading) {
        var isLate by remember(shown.photo) { mutableStateOf(false) }
        LaunchedEffect(shown.photo) {
            delay(LOADING_BOX_AFTER_MILLIS)
            isLate = true
        }
        if (!isLate) return
    }
    PhotoArea(areaContent(shown.picture), Alignment.Center)
}

private const val LOADING_BOX_AFTER_MILLIS = 150L

private fun wordsOf(notice: EndNotice) = when (notice) {
    EndNotice.FIRST -> Res.string.first_photo
    EndNotice.LAST -> Res.string.last_photo
    EndNotice.ONLY -> Res.string.only_photo
}

@Composable
private fun Explanation(state: FullWindowState) {
    DialogFrame(
        title = stringResource(Res.string.full_window),
        overPhoto = true,
        buttons = {
            KitButton(
                stringResource(Res.string.full_window_dont_explain_again), ButtonKind.SECONDARY,
                modifier = Modifier.testTag(DONT_EXPLAIN_AGAIN_TAG), onClick = state::dontExplainAgain,
            )
            KitButton(
                stringResource(Res.string.dialog_ok), ButtonKind.PRIMARY,
                modifier = Modifier.focusOnOpen(FullWindowExplanation).testTag(DIALOG_MAIN_TAG), onClick = state::closeExplanation,
            )
        },
    ) {
        KitText(stringResource(Res.string.full_window_explanation), TextKind.BODY)
        BulletList(
            listOf(
                Emphasis.fill(
                    stringResource(Res.string.full_window_stepping),
                    Emphasis.strong(stringResource(Res.string.full_window_next_photo)),
                    Emphasis.strong(stringResource(Res.string.full_window_photo_before)),
                    Emphasis.strong(stringResource(Res.string.next)),
                    Emphasis.strong(stringResource(Res.string.previous)),
                ),
                Emphasis.fill(
                    stringResource(Res.string.full_window_leaving),
                    Emphasis.strong(stringResource(Res.string.full_window_to_leave)),
                    Emphasis.strong(stringResource(Res.string.leave_full_window)),
                ),
            ),
            Modifier.padding(top = Theme.spacing.s3),
        )
    }
}
