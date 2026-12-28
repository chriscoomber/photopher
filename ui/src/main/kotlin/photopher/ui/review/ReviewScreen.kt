package photopher.ui.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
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
import photopher.ui.strings.left_out_damaged_heading
import photopher.ui.strings.left_out_explanation
import photopher.ui.strings.left_out_images
import photopher.ui.strings.left_out_in_folders
import photopher.ui.strings.left_out_none_waiting
import photopher.ui.strings.left_out_nothing_shown
import photopher.ui.strings.left_out_show
import photopher.ui.strings.left_out_title
import photopher.ui.strings.photo_damaged_body
import photopher.ui.strings.photo_loading
import androidx.compose.ui.text.AnnotatedString

/**
 * Images left out: what the images are, how many there are, the list of them by folder, and the one whose **Show** was
 * pressed last. With nothing left out it says so instead. [barHeight] is the message bar's height while one shows.
 */
@Composable
fun ReviewScreen(state: ReviewState, barHeight: Dp?) {
    val list by state.list.collectAsState()
    val shown by state.shown.collectAsState()
    val title = stringResource(Res.string.left_out_title)
    when (val current = list) {
        LeftOutList.Loading -> ReviewPageWithoutList(title, emptyText = null)
        is LeftOutList.Loaded ->
            if (current.folders.isEmpty()) {
                ReviewPageWithoutList(title, stringResource(Res.string.left_out_none_waiting))
            } else {
                LoadedList(title, current, shown, state, barHeight)
            }
    }
}

@Composable
private fun LoadedList(title: String, list: LeftOutList.Loaded, shown: ShownImage?, state: ReviewState, barHeight: Dp?) {
    val show = stringResource(Res.string.left_out_show)
    val images = pluralStringResource(Res.plurals.left_out_images, list.images, Formats.count(list.images))
    val folders = list.folders.size
    ReviewPage(
        title = title,
        explanation = stringResource(Res.string.left_out_explanation),
        count = pluralStringResource(Res.plurals.left_out_in_folders, folders, images, Formats.count(folders)),
        startLine = Emphasis.fill(stringResource(Res.string.left_out_nothing_shown), Emphasis.name(show)),
        groups = list.folders.map { folder ->
            ReviewGroup(
                folder.id.value, folder.heading, folder.place,
                folder.images.map { image ->
                    ReviewRow(image.id.value, image.fileName, shown = image.id == shown?.item?.id, show) { state.show(image) }
                },
            )
        },
        shown = shown?.let { ReviewShown(pictureOf(it.picture), it.item.fileName, it.press) },
        barHeight = barHeight,
    )
}

@Composable
private fun pictureOf(picture: PictureView): ReviewPicture = when (picture) {
    PictureView.Loading -> ReviewPicture.Note(AnnotatedString(stringResource(Res.string.photo_loading)))
    is PictureView.Shown -> ReviewPicture.Image(picture.bitmap)
    PictureView.Damaged ->
        ReviewPicture.Message(stringResource(Res.string.left_out_damaged_heading), stringResource(Res.string.photo_damaged_body))
}
