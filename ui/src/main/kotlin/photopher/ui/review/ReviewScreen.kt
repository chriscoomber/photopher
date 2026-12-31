package photopher.ui.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import photopher.ui.kit.ReviewAction
import photopher.ui.kit.ReviewEnd
import photopher.ui.kit.ReviewGone
import photopher.ui.kit.ReviewGroup
import photopher.ui.kit.ReviewPage
import photopher.ui.kit.ReviewPageWithoutList
import photopher.ui.kit.ReviewPicture
import photopher.ui.kit.ReviewRow
import photopher.ui.kit.ReviewShown
import photopher.ui.photo.PictureView
import photopher.ui.strings.Emphasis
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.its_a_photo
import photopher.ui.strings.left_out_damaged_heading
import photopher.ui.strings.left_out_explanation
import photopher.ui.strings.left_out_images
import photopher.ui.strings.left_out_gone
import photopher.ui.strings.left_out_in_folders
import photopher.ui.strings.left_out_none_to_check
import photopher.ui.strings.left_out_none_waiting
import photopher.ui.strings.left_out_nothing_shown
import photopher.ui.strings.left_out_show
import photopher.ui.strings.left_out_title
import photopher.ui.strings.marked_folder_not_photos
import photopher.ui.strings.marked_not_photo
import photopher.ui.strings.marked_photo
import photopher.ui.strings.none_are_photos
import photopher.ui.strings.not_a_photo
import photopher.ui.strings.photo_damaged_body
import photopher.ui.strings.photo_loading
import photopher.ui.strings.undo
import androidx.compose.ui.text.AnnotatedString

/**
 * Images left out: what the images are, how many there are, the list of them by folder, and the one whose **Show** was
 * pressed last, or that its file has gone, with the buttons that say which are photos. With nothing left out it says so instead. [barHeight] is the message bar's height while one shows.
 */
@Composable
fun ReviewScreen(state: ReviewState, barHeight: Dp?) {
    val list by state.list.collectAsState()
    val shown by state.shown.collectAsState()
    val title = stringResource(Res.string.left_out_title)
    val gone = shown?.takeIf { it.gone }?.let {
        ReviewGone(Emphasis.fill(stringResource(Res.string.left_out_gone), Emphasis.name(it.item.fileName)), it.place, it.press)
    }
    when (val current = list) {
        LeftOutList.Loading -> ReviewPageWithoutList(title, emptyText = null)
        is LeftOutList.Loaded ->
            if (current.groups.isEmpty()) {
                ReviewPageWithoutList(title, stringResource(Res.string.left_out_none_waiting), gone?.words)
            } else {
                LoadedList(title, current, shown?.takeUnless { it.gone }, gone, state, barHeight)
            }
    }
}

@Composable
private fun LoadedList(title: String, list: LeftOutList.Loaded, shown: ShownImage?, gone: ReviewGone?, state: ReviewState, barHeight: Dp?) {
    val show = stringResource(Res.string.left_out_show)
    val images = pluralStringResource(Res.plurals.left_out_images, list.waiting, Formats.count(list.waiting))
    val folders = list.waitingFolders
    ReviewPage(
        title = title,
        explanation = Emphasis.fill(
            stringResource(Res.string.left_out_explanation),
            Emphasis.name(stringResource(Res.string.its_a_photo)), Emphasis.name(stringResource(Res.string.not_a_photo)),
        ),
        count = when (list.waiting) {
            0 -> stringResource(Res.string.left_out_none_to_check)
            else -> pluralStringResource(Res.plurals.left_out_in_folders, folders, images, Formats.count(folders))
        },
        startLine = Emphasis.fill(stringResource(Res.string.left_out_nothing_shown), Emphasis.name(show)),
        groups = list.groups.map { group ->
            ReviewGroup(
                group.folder.id.value, group.folder.heading, group.folder.place, headingEnd(group, state),
                group.rows.map { row ->
                    ReviewRow(row.item.id.value, row.item.fileName, shown = row.item.id == shown?.item?.id, rowEnd(row, show, state))
                },
            )
        },
        shown = shown?.let { ReviewShown(pictureOf(it.picture), it.item.fileName, it.press) },
        gone = gone,
        barHeight = barHeight,
    )
}

/** The row's buttons, or once it is marked, what it was marked as. */
@Composable
private fun rowEnd(row: LeftOutRow, show: String, state: ReviewState): ReviewEnd {
    val id = row.item.id
    val undo = ReviewAction(stringResource(Res.string.undo)) { state.undo(id) }
    return when (row.mark) {
        RowMark.None -> ReviewEnd.Buttons(
            listOf(
                ReviewAction(show) { state.show(row.item) },
                ReviewAction(stringResource(Res.string.its_a_photo)) { state.markPhoto(id) },
                ReviewAction(stringResource(Res.string.not_a_photo)) { state.markNotPhoto(id) },
            ),
        )
        RowMark.Photo -> ReviewEnd.Status(stringResource(Res.string.marked_photo), undo)
        RowMark.NotPhoto -> ReviewEnd.Status(stringResource(Res.string.marked_not_photo), undo)
        RowMark.WithFolder -> ReviewEnd.Status(stringResource(Res.string.marked_not_photo), undo = null)
    }
}

/** The heading's button for the whole folder, or how many images it marked; null when no image waits. */
@Composable
private fun headingEnd(group: LeftOutGroup, state: ReviewState): ReviewEnd? {
    val folder = group.folder.id
    val marked = group.marked
    return when {
        marked != null -> ReviewEnd.Status(
            pluralStringResource(Res.plurals.marked_folder_not_photos, marked, Formats.count(marked)),
            ReviewAction(stringResource(Res.string.undo)) { state.undoFolder(folder) },
        )
        group.canMarkAll -> ReviewEnd.Buttons(listOf(ReviewAction(stringResource(Res.string.none_are_photos)) { state.markFolder(folder) }))
        else -> null
    }
}

@Composable
private fun pictureOf(picture: PictureView): ReviewPicture = when (picture) {
    PictureView.Loading -> ReviewPicture.Note(AnnotatedString(stringResource(Res.string.photo_loading)))
    is PictureView.Shown -> ReviewPicture.Image(picture.bitmap)
    PictureView.Damaged ->
        ReviewPicture.Message(stringResource(Res.string.left_out_damaged_heading), stringResource(Res.string.photo_damaged_body))
}
