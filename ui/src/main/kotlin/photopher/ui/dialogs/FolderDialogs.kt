package photopher.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.platform.testTag
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.DIALOG_MAIN_TAG
import photopher.ui.kit.DialogFrame
import photopher.ui.kit.KitButton
import photopher.ui.kit.KitText
import photopher.ui.kit.NameBox
import photopher.ui.kit.PlaceText
import photopher.ui.kit.ReasonLine
import photopher.ui.kit.focusOnOpen
import photopher.ui.kit.TextKind
import photopher.ui.kit.TextTone
import photopher.ui.kit.YellowNote
import photopher.ui.strings.Emphasis
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.already_in_body
import photopher.ui.strings.already_in_title
import photopher.ui.strings.change_name
import photopher.ui.strings.change_name_explanation
import photopher.ui.strings.dialog_cancel
import photopher.ui.strings.dialog_ok
import photopher.ui.strings.name_folder_add
import photopher.ui.strings.name_folder_add_to_list
import photopher.ui.strings.name_folder_at_limit
import photopher.ui.strings.name_folder_empty
import photopher.ui.strings.name_folder_explanation
import photopher.ui.strings.name_folder_question
import photopher.ui.strings.name_folder_taken
import photopher.ui.strings.name_folder_title
import photopher.ui.strings.name_list
import photopher.ui.strings.name_list_last
import photopher.ui.strings.stop_using_albums
import photopher.ui.strings.stop_using_albums_count
import photopher.ui.strings.stop_using_body
import photopher.ui.strings.stop_using_body_nothing
import photopher.ui.strings.stop_using_choices
import photopher.ui.strings.stop_using_folder
import photopher.ui.strings.stop_using_nothing_lost
import photopher.ui.strings.stop_using_nothing_lost_computer
import photopher.ui.strings.stop_using_staying
import photopher.ui.strings.stop_using_still_shown
import photopher.ui.strings.stop_using_title
import photopher.ui.theme.Theme

/** The test tag of the box about the photos that leave albums, in the dialog about no longer using a folder. */
const val STOP_ALBUMS_TAG = "stopAlbums"

/** The test tag of the box about the choices that are forgotten, in that dialog. */
const val STOP_CHOICES_TAG = "stopChoices"

/**
 * Draws [dialog]: "Name this folder", "Change name", "Already in Photopher" or "Stop using" the folder. [onMain] is its main button (**Add folder**, **Add to
 * the list**, **Change name**, **OK** or **Stop using this folder**), [onSafe] its **Cancel**. It holds no logic: the name rules are [NameBoxState]'s.
 */
@Composable
fun FolderDialogView(dialog: FolderDialog, onMain: () -> Unit, onSafe: () -> Unit) {
    when (dialog) {
        is FolderDialog.NameIt -> NameFolderDialog(dialog, onMain, onSafe)
        is FolderDialog.AlreadyIn -> AlreadyInDialog(dialog, onMain)
        is FolderDialog.StopUsing -> StopUsingDialog(dialog, onMain, onSafe)
    }
}

@Composable
private fun NameFolderDialog(dialog: FolderDialog.NameIt, onMain: () -> Unit, onSafe: () -> Unit) {
    val spacing = Theme.spacing
    val state = dialog.name
    val focus = remember(dialog) { FocusRequester() }
    // The cursor goes into the box at once, with the filled-in name selected, so typing replaces it.
    LaunchedEffect(dialog) { focus.requestFocus() }
    val main = when (dialog.purpose) {
        NamePurpose.ADD_FOLDER -> stringResource(Res.string.name_folder_add)
        NamePurpose.ADD_TO_LIST -> stringResource(Res.string.name_folder_add_to_list)
        NamePurpose.CHANGE_NAME -> stringResource(Res.string.change_name)
    }
    val isChange = dialog.purpose == NamePurpose.CHANGE_NAME
    DialogFrame(
        title = stringResource(if (isChange) Res.string.change_name else Res.string.name_folder_title),
        buttons = {
            KitButton(stringResource(Res.string.dialog_cancel), ButtonKind.SECONDARY, onClick = onSafe)
            KitButton(main, ButtonKind.PRIMARY, enabled = state.canConfirm, modifier = Modifier.testTag(DIALOG_MAIN_TAG), onClick = onMain)
        },
    ) {
        KitText(stringResource(Res.string.name_folder_question), TextKind.BODY)
        androidx.compose.foundation.layout.Box(Modifier.padding(top = spacing.s3)) {
            NameBox(state.field, state::edit, problem = state.reason is NameReason.Taken, focusRequester = focus)
        }
        PlaceText(dialog.place, Modifier.padding(top = spacing.s1))
        when (val reason = state.reason) {
            null -> Unit
            NameReason.Empty -> ReasonLine(AnnotatedString(stringResource(Res.string.name_folder_empty)), problem = false, Modifier.padding(top = spacing.s2))
            NameReason.AtLimit -> ReasonLine(AnnotatedString(stringResource(Res.string.name_folder_at_limit)), problem = false, Modifier.padding(top = spacing.s2))
            is NameReason.Taken -> ReasonLine(
                Emphasis.fill(stringResource(Res.string.name_folder_taken), Emphasis.name(reason.existing)),
                problem = true,
                Modifier.padding(top = spacing.s2),
            )
        }
        val explanation = if (isChange) Res.string.change_name_explanation else Res.string.name_folder_explanation
        KitText(stringResource(explanation), TextKind.BODY, TextTone.MUTED, modifier = Modifier.padding(top = spacing.s3))
    }
}

@Composable
private fun AlreadyInDialog(dialog: FolderDialog.AlreadyIn, onOk: () -> Unit) {
    DialogFrame(
        title = stringResource(Res.string.already_in_title),
        buttons = { KitButton(stringResource(Res.string.dialog_ok), ButtonKind.PRIMARY, modifier = Modifier.focusOnOpen(dialog).testTag(DIALOG_MAIN_TAG), onClick = onOk) },
    ) {
        KitText(Emphasis.fill(stringResource(Res.string.already_in_body), Emphasis.name(dialog.name)), TextKind.BODY)
        PlaceText(dialog.place, Modifier.padding(top = Theme.spacing.s1))
    }
}

/** **Cancel** comes first, is the plain choice and has the focus: stopping can't be undone. */
@Composable
private fun StopUsingDialog(dialog: FolderDialog.StopUsing, onMain: () -> Unit, onSafe: () -> Unit) {
    DialogFrame(
        title = stringResource(Res.string.stop_using_title, dialog.name),
        buttons = {
            KitButton(stringResource(Res.string.dialog_cancel), ButtonKind.PRIMARY, modifier = Modifier.focusOnOpen(dialog), onClick = onSafe)
            KitButton(stringResource(Res.string.stop_using_folder), ButtonKind.CAUTION, modifier = Modifier.testTag(DIALOG_MAIN_TAG), onClick = onMain)
        },
    ) {
        if (dialog.insideOf == null) StopUsingLoses(dialog) else StopUsingLosesNothing(dialog.name, dialog.insideOf)
    }
}

@Composable
private fun StopUsingLoses(dialog: FolderDialog.StopUsing) {
    val spacing = Theme.spacing
    KitText(Emphasis.fill(stringResource(Res.string.stop_using_body), Emphasis.strong(stringResource(Res.string.stop_using_body_nothing))), TextKind.BODY)
    val hasAlbums = dialog.photosInAlbums > 0
    Column(Modifier.padding(top = if (hasAlbums || dialog.forgetsChoices) spacing.s3 else 0.dp), verticalArrangement = Arrangement.spacedBy(spacing.s2)) {
        if (hasAlbums) YellowNote(albumsLostWords(dialog.photosInAlbums, dialog.albums), Modifier.testTag(STOP_ALBUMS_TAG))
        if (dialog.forgetsChoices) YellowNote(AnnotatedString(stringResource(Res.string.stop_using_choices)), Modifier.testTag(STOP_CHOICES_TAG))
    }
    if (dialog.staying.isNotEmpty()) {
        val names = Emphasis.names(dialog.staying, stringResource(Res.string.name_list), last = stringResource(Res.string.name_list_last))
        KitText(Emphasis.fill(pluralStringResource(Res.plurals.stop_using_staying, dialog.staying.size), names), TextKind.BODY, modifier = Modifier.padding(top = spacing.s3))
    }
}

@Composable
private fun albumsLostWords(photos: Int, albums: List<String>): AnnotatedString = Emphasis.fill(
    pluralStringResource(Res.plurals.stop_using_albums, photos),
    Emphasis.strong(pluralStringResource(Res.plurals.stop_using_albums_count, photos, Formats.count(photos))),
    Emphasis.names(albums, stringResource(Res.string.name_list)),
)

@Composable
private fun StopUsingLosesNothing(name: String, insideOf: String) {
    KitText(Emphasis.fill(stringResource(Res.string.stop_using_still_shown), Emphasis.name(name), Emphasis.name(insideOf)), TextKind.BODY)
    KitText(
        Emphasis.fill(stringResource(Res.string.stop_using_nothing_lost), Emphasis.strong(stringResource(Res.string.stop_using_nothing_lost_computer))),
        TextKind.BODY, modifier = Modifier.padding(top = Theme.spacing.s3),
    )
}
