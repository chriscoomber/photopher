package photopher.ui.photo

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.stringResource
import photopher.core.photo.PhotoId
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.DetailsField
import photopher.ui.kit.DetailsPanel
import photopher.ui.kit.KitButton
import photopher.ui.kit.PathRowUp
import photopher.ui.kit.PhotoArea
import photopher.ui.kit.PhotoAreaContent
import photopher.ui.kit.PhotoButtons
import photopher.ui.kit.PhotoPathPart
import photopher.ui.kit.PhotoPathRow
import photopher.ui.kit.PhotoViewFrame
import photopher.ui.kit.PhotoViewLayoutRule
import photopher.ui.kit.StepButton
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.add_to_album
import photopher.ui.strings.albums
import photopher.ui.strings.back_to
import photopher.ui.strings.copy_picture
import photopher.ui.strings.date_taken_value
import photopher.ui.strings.details_camera
import photopher.ui.strings.details_date_taken
import photopher.ui.strings.details_file_name
import photopher.ui.strings.details_folder
import photopher.ui.strings.details_not_known
import photopher.ui.strings.my_photos
import photopher.ui.strings.next
import photopher.ui.strings.not_a_photo
import photopher.ui.strings.path_separator
import photopher.ui.strings.photo_damaged_body
import photopher.ui.strings.photo_damaged_heading
import photopher.ui.strings.photo_loading
import photopher.ui.strings.photo_position
import photopher.ui.strings.previous
import photopher.ui.strings.reason_damaged
import photopher.ui.strings.show_in_full_window
import photopher.ui.strings.take_out_of_album
import photopher.ui.theme.Theme

/** The test tag of the photo view's **Add to album…**. */
const val ADD_TO_ALBUM_TAG = "addToAlbum"

/** The test tag of the photo view's **Take out of this album**. */
const val TAKE_OUT_OF_ALBUM_TAG = "takeOutOfAlbum"

/** The test tag of the photo view's **Show in full window**. */
const val SHOW_IN_FULL_WINDOW_TAG = "showInFullWindow"

/**
 * The photo view in My photos' main column: its path row, then the photo with Previous, Next, the details panel and
 * the button row, in the normal or narrow layout by the content width. [messageRoom] is the room kept under the
 * buttons for the message bar; [barShowing] says whether a message shows now. Shows nothing while [state] has no
 * photo. **Add to album…** calls [onAddToAlbum] with the photo on screen; it needs no picture, so it works while one
 * is loading or can't be shown. Neither does **Take out of this album**, there for a photo opened from an album,
 * nor **Show in full window**, which calls [onFullWindow].
 */
@Composable
fun PhotoView(state: PhotoViewState, messageRoom: Dp, barShowing: Boolean, onAddToAlbum: (PhotoId) -> Unit, onFullWindow: () -> Unit) {
    val screen by state.screen.collectAsState()
    val shown = screen ?: return
    val myPhotos = stringResource(Res.string.my_photos)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val narrow = PhotoViewLayoutRule.isNarrow(maxWidth, Theme.sizes.photoViewSwitchContentWidth)
        Column(Modifier.fillMaxSize()) {
            PhotoPathRow(
                back = PathRowUp(stringResource(Res.string.back_to, shown.groupName ?: myPhotos), state::back),
                parts = listOf(PhotoPathPart(if (shown.inAlbum) stringResource(Res.string.albums) else myPhotos, userData = false)) +
                    shown.path.map { PhotoPathPart(it, userData = true) },
                separator = stringResource(Res.string.path_separator),
                position = stringResource(Res.string.photo_position, Formats.count(shown.position), Formats.count(shown.count)),
                longestPosition = stringResource(Res.string.photo_position, Formats.count(shown.count), Formats.count(shown.count)),
                edgeBelow = narrow,
            )
            Column(Modifier.fillMaxWidth().weight(1f)) {
                PhotoViewFrame(
                    narrow = narrow,
                    messageRoom = messageRoom,
                    barShowing = barShowing,
                    previous = StepButton(stringResource(Res.string.previous), shown.canGoPrevious, { state.previous() }),
                    next = StepButton(stringResource(Res.string.next), shown.canGoNext, { state.next() }),
                    reason = if (shown.picture is PictureView.Damaged) stringResource(Res.string.reason_damaged) else null,
                    photoArea = { PhotoArea(areaContent(shown.picture)) },
                    details = { DetailsPanel(detailsFields(shown.details)) },
                    buttons = {
                        PhotoButtons(
                            last = {
                                KitButton(
                                    stringResource(Res.string.show_in_full_window), ButtonKind.SECONDARY,
                                    modifier = Modifier.testTag(SHOW_IN_FULL_WINDOW_TAG), onClick = onFullWindow,
                                )
                            },
                        ) {
                            KitButton(stringResource(Res.string.copy_picture), ButtonKind.PRIMARY, enabled = shown.canCopy, onClick = state::copy)
                            KitButton(
                                stringResource(Res.string.add_to_album), ButtonKind.SECONDARY,
                                modifier = Modifier.testTag(ADD_TO_ALBUM_TAG), onClick = { onAddToAlbum(shown.photo) },
                            )
                            // One or the other: beside "Take out of this album", "Not a photo" would look like a second way to do that.
                            if (shown.inAlbum) {
                                KitButton(
                                    stringResource(Res.string.take_out_of_album), ButtonKind.SECONDARY,
                                    modifier = Modifier.testTag(TAKE_OUT_OF_ALBUM_TAG), onClick = state::takeOutOfAlbum,
                                )
                            } else {
                                KitButton(stringResource(Res.string.not_a_photo), ButtonKind.SECONDARY, onClick = state::notAPhoto)
                            }
                        }
                    },
                )
            }
        }
    }
}

/** What stands in the photo's place for [picture]: itself, or the words of the box that says why it isn't there. */
@Composable
internal fun areaContent(picture: PictureView): PhotoAreaContent = when (picture) {
    is PictureView.Shown -> PhotoAreaContent.Picture(picture.bitmap)
    PictureView.Loading -> PhotoAreaContent.Loading(stringResource(Res.string.photo_loading))
    PictureView.Damaged -> PhotoAreaContent.Message(
        stringResource(Res.string.photo_damaged_heading), stringResource(Res.string.photo_damaged_body),
    )
}

/**
 * The four fields, always all shown so the panel keeps its size. While the details are still being read (a moment)
 * the values are blank rather than "Not known", which would be wrong (marked as the user's own, as they are
 * not Photopher's words).
 */
@Composable
private fun detailsFields(details: PhotoDetailsView?): List<DetailsField> {
    val dateName = stringResource(Res.string.details_date_taken)
    val folderName = stringResource(Res.string.details_folder)
    val cameraName = stringResource(Res.string.details_camera)
    val fileName = stringResource(Res.string.details_file_name)
    if (details == null) return listOf(dateName, folderName, cameraName, fileName).map { DetailsField(it, "", userData = true) }
    val notKnown = stringResource(Res.string.details_not_known)
    val separator = stringResource(Res.string.path_separator)
    val taken = details.takenAt?.let { Formats.dateTaken(it) }
    val takenText = taken?.let { stringResource(Res.string.date_taken_value, it.weekday, it.day, it.month, it.year, it.time) }
    val camera = Formats.camera(details.camera)
    val folder = details.folderNames.takeIf { it.isNotEmpty() }?.joinToString(" $separator ")
    return listOf(
        DetailsField(dateName, takenText ?: notKnown, userData = false),
        DetailsField(folderName, folder ?: notKnown, userData = folder != null, place = details.folderPlace),
        // A camera's make and model are as the camera recorded them, so the pseudo-language leaves them alone.
        DetailsField(cameraName, camera ?: notKnown, userData = camera != null),
        DetailsField(fileName, details.fileName, userData = true),
    )
}
