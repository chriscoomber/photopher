package photopher.ui.albums

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import photopher.core.album.AlbumId
import photopher.ui.dialogs.NameReason
import photopher.ui.kit.AlbumRow
import photopher.ui.kit.AlbumRowEnd
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DialogFrame
import photopher.ui.kit.KitButton
import photopher.ui.kit.KitIcon
import photopher.ui.kit.KitText
import photopher.ui.kit.NameBox
import photopher.ui.kit.ReasonLine
import photopher.ui.kit.TextKind
import photopher.ui.strings.Emphasis
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.add_photo_new_album
import photopher.ui.strings.add_photo_no_albums
import photopher.ui.strings.add_photo_title
import photopher.ui.strings.already_in_album
import photopher.ui.strings.dialog_cancel
import photopher.ui.strings.make_album
import photopher.ui.strings.name_album_question
import photopher.ui.strings.name_album_taken
import photopher.ui.strings.name_folder_at_limit
import photopher.ui.strings.new_album
import photopher.ui.strings.tile_photo_count
import photopher.ui.theme.Theme

/** The test tag of **New album…** in the add-a-photo dialog. */
const val DIALOG_NEW_ALBUM_TAG = "dialogNewAlbum"

/** The test tag of album [id] in the add-a-photo dialog. */
fun albumChoiceTag(id: AlbumId): String = "albumChoice-${id.value}"

/** Draws [dialog] and passes what is pressed in it to [flow]. It holds no logic. */
@Composable
fun AlbumDialogView(dialog: AlbumDialog, flow: AlbumFlow) {
    when (dialog) {
        is AlbumDialog.AddPhoto -> AddPhotoDialog(dialog, flow)
        is AlbumDialog.NameIt -> NameAlbumDialog(dialog, flow)
    }
}

@Composable
private fun AddPhotoDialog(dialog: AlbumDialog.AddPhoto, flow: AlbumFlow) {
    val focus = remember(dialog) { FocusRequester() }
    // Into the dialog at once, so the keyboard reaches the albums and never the button behind that opened it.
    LaunchedEffect(dialog) { focus.requestFocus() }
    DialogFrame(
        title = stringResource(Res.string.add_photo_title),
        buttons = { KitButton(stringResource(Res.string.dialog_cancel), ButtonKind.SECONDARY, onClick = flow::dismiss) },
    ) {
        if (dialog.albums.isEmpty()) {
            KitText(stringResource(Res.string.add_photo_no_albums), TextKind.BODY, modifier = Modifier.padding(bottom = Theme.spacing.s3))
        }
        // The scrolling body cuts off what is drawn outside it: room for the focus ring.
        Column(Modifier.padding(vertical = Theme.spacing.s2), verticalArrangement = Arrangement.spacedBy(Theme.spacing.s2)) {
            AlbumRow(
                stringResource(Res.string.add_photo_new_album), end = null, icon = KitIcon.PLUS,
                modifier = Modifier.focusRequester(focus).testTag(DIALOG_NEW_ALBUM_TAG), onClick = flow::newAlbumForPhoto,
            )
            for (album in dialog.albums) {
                val end = if (album.holdsIt) {
                    AlbumRowEnd.Held(stringResource(Res.string.already_in_album))
                } else {
                    AlbumRowEnd.Count(pluralStringResource(Res.plurals.tile_photo_count, album.photoCount, Formats.count(album.photoCount)))
                }
                AlbumRow(album.name, end, Modifier.testTag(albumChoiceTag(album.id)), userData = true) { flow.choose(album) }
            }
        }
    }
}

@Composable
private fun NameAlbumDialog(dialog: AlbumDialog.NameIt, flow: AlbumFlow) {
    val spacing = Theme.spacing
    val state = dialog.name
    val focus = remember(dialog) { FocusRequester() }
    LaunchedEffect(dialog) { focus.requestFocus() }
    DialogFrame(
        title = stringResource(Res.string.new_album),
        buttons = {
            KitButton(stringResource(Res.string.dialog_cancel), ButtonKind.SECONDARY, onClick = flow::dismiss)
            KitButton(
                stringResource(Res.string.make_album), ButtonKind.PRIMARY, enabled = dialog.mainEnabled,
                modifier = Modifier.testTag(DIALOG_MAIN_TAG), onClick = flow::confirm,
            )
        },
    ) {
        KitText(stringResource(Res.string.name_album_question), TextKind.BODY)
        // The room under the box is also the focus ring's, which the scrolling body would cut off.
        Box(Modifier.padding(top = spacing.s3, bottom = spacing.s2)) {
            NameBox(state.field, state::edit, problem = state.reason is NameReason.Taken, focusRequester = focus)
        }
        when (val reason = state.reason) {
            // An empty box needs no words: nothing has gone wrong, and the question over it says what to do.
            null, NameReason.Empty -> Unit
            NameReason.AtLimit -> ReasonLine(AnnotatedString(stringResource(Res.string.name_folder_at_limit)), problem = false)
            is NameReason.Taken -> ReasonLine(
                Emphasis.fill(stringResource(Res.string.name_album_taken), Emphasis.name(reason.existing)),
                problem = true,
            )
        }
    }
}
