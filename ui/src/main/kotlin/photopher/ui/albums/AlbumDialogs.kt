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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import photopher.core.album.AlbumId
import photopher.ui.dialogs.NameBoxState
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
import photopher.ui.kit.TextTone
import photopher.ui.kit.focusOnOpen
import photopher.ui.strings.Emphasis
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.add_photo_new_album
import photopher.ui.strings.add_photo_no_albums
import photopher.ui.strings.add_photo_title
import photopher.ui.strings.add_photos_title
import photopher.ui.strings.already_in_album
import photopher.ui.strings.delete_album
import photopher.ui.strings.delete_album_body
import photopher.ui.strings.delete_album_body_empty
import photopher.ui.strings.delete_album_not
import photopher.ui.strings.delete_album_title
import photopher.ui.strings.dialog_cancel
import photopher.ui.strings.make_album
import photopher.ui.strings.name_album_later
import photopher.ui.strings.name_album_question
import photopher.ui.strings.name_album_taken
import photopher.ui.strings.name_folder_at_limit
import photopher.ui.strings.new_album
import photopher.ui.strings.rename
import photopher.ui.strings.rename_album
import photopher.ui.strings.rename_album_label
import photopher.ui.strings.tile_photo_count
import photopher.ui.theme.Theme

/** The test tag of **New album…** in the add-to-album dialog. */
const val DIALOG_NEW_ALBUM_TAG = "dialogNewAlbum"

/** The test tag of album [id] in the add-to-album dialog. */
fun albumChoiceTag(id: AlbumId): String = "albumChoice-${id.value}"

/** Draws [dialog] and passes what is pressed in it to [flow]. It holds no logic. */
@Composable
fun AlbumDialogView(dialog: AlbumDialog, flow: AlbumFlow) {
    when (dialog) {
        is AlbumDialog.AddPhotos -> AddPhotosDialog(dialog, flow)
        is AlbumDialog.NameIt -> NameBoxDialog(
            dialog, dialog.name, flow, title = stringResource(Res.string.new_album), question = stringResource(Res.string.name_album_question),
            main = stringResource(Res.string.make_album), note = stringResource(Res.string.name_album_later),
        )
        is AlbumDialog.Rename -> NameBoxDialog(
            dialog, dialog.name, flow, title = stringResource(Res.string.rename_album), question = stringResource(Res.string.rename_album_label),
            main = stringResource(Res.string.rename), note = null,
        )
        is AlbumDialog.Delete -> DeleteAlbumDialog(dialog, flow)
    }
}

@Composable
private fun AddPhotosDialog(dialog: AlbumDialog.AddPhotos, flow: AlbumFlow) {
    DialogFrame(
        title = when (val what = dialog.what) {
            is PhotosToAdd.Open -> stringResource(Res.string.add_photo_title)
            is PhotosToAdd.Selected -> pluralStringResource(Res.plurals.add_photos_title, what.photos.size, Formats.count(what.photos.size))
        },
        buttons = { KitButton(stringResource(Res.string.dialog_cancel), ButtonKind.SECONDARY, onClick = flow::dismiss) },
    ) {
        if (dialog.albums.isEmpty()) {
            KitText(stringResource(Res.string.add_photo_no_albums), TextKind.BODY, modifier = Modifier.padding(bottom = Theme.spacing.s3))
        }
        // The scrolling body cuts off what is drawn outside it: room for the focus ring.
        Column(Modifier.padding(vertical = Theme.spacing.s2), verticalArrangement = Arrangement.spacedBy(Theme.spacing.s2)) {
            AlbumRow(
                stringResource(Res.string.add_photo_new_album), end = null, icon = KitIcon.PLUS,
                modifier = Modifier.focusOnOpen(dialog).testTag(DIALOG_NEW_ALBUM_TAG), onClick = flow::newAlbumFromList,
            )
            for (album in dialog.albums) {
                val end = if (album.holdsThem) {
                    AlbumRowEnd.Held(stringResource(Res.string.already_in_album))
                } else {
                    AlbumRowEnd.Count(pluralStringResource(Res.plurals.tile_photo_count, album.photoCount, Formats.count(album.photoCount)))
                }
                AlbumRow(album.name, end, Modifier.testTag(albumChoiceTag(album.id)), userData = true) { flow.choose(album) }
            }
        }
    }
}

/** A dialog that asks for an album's name in [state]'s box, with [question] over it and [note], if any, under it. */
@Composable
private fun NameBoxDialog(dialog: AlbumDialog, state: NameBoxState, flow: AlbumFlow, title: String, question: String, main: String, note: String?) {
    val spacing = Theme.spacing
    val focus = remember(dialog) { FocusRequester() }
    LaunchedEffect(dialog) { focus.requestFocus() }
    DialogFrame(
        title = title,
        buttons = {
            KitButton(stringResource(Res.string.dialog_cancel), ButtonKind.SECONDARY, onClick = flow::dismiss)
            KitButton(
                main, ButtonKind.PRIMARY, enabled = dialog.mainEnabled,
                modifier = Modifier.testTag(DIALOG_MAIN_TAG), onClick = flow::confirm,
            )
        },
    ) {
        KitText(question, TextKind.BODY)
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
        // 12 under the box or the reason line; the box has left 8 of it already.
        val underReason = state.reason is NameReason.AtLimit || state.reason is NameReason.Taken
        note?.let { KitText(it, TextKind.BODY, TextTone.MUTED, modifier = Modifier.padding(top = if (underReason) spacing.s3 else spacing.s1)) }
    }
}

/** A risky dialog: the emphasised button is **Cancel**, which also has the focus as it opens, so a stray Enter deletes nothing. */
@Composable
private fun DeleteAlbumDialog(dialog: AlbumDialog.Delete, flow: AlbumFlow) {
    DialogFrame(
        title = stringResource(Res.string.delete_album_title, dialog.name),
        buttons = {
            KitButton(stringResource(Res.string.dialog_cancel), ButtonKind.PRIMARY, modifier = Modifier.focusOnOpen(dialog), onClick = flow::dismiss)
            KitButton(
                stringResource(Res.string.delete_album), ButtonKind.CAUTION,
                modifier = Modifier.testTag(DIALOG_MAIN_TAG), onClick = flow::confirm,
            )
        },
    ) {
        val body = if (dialog.photoCount == 0) {
            AnnotatedString(stringResource(Res.string.delete_album_body_empty))
        } else {
            Emphasis.fill(
                pluralStringResource(Res.plurals.delete_album_body, dialog.photoCount),
                Emphasis.plain(Formats.count(dialog.photoCount)),
                Emphasis.strong(stringResource(Res.string.delete_album_not)),
            )
        }
        KitText(body, TextKind.BODY)
    }
}
