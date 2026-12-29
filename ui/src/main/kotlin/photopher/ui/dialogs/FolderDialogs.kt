package photopher.ui.dialogs

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.AnnotatedString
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
import photopher.ui.strings.Emphasis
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
import photopher.ui.theme.Theme

/**
 * Draws [dialog]: "Name this folder", "Change name" or "Already in Photopher". [onMain] is its main button (**Add folder**, **Add to
 * the list**, **Change name** or **OK**), [onSafe] its **Cancel**. It holds no logic: the name rules are [NameBoxState]'s.
 */
@Composable
fun FolderDialogView(dialog: FolderDialog, onMain: () -> Unit, onSafe: () -> Unit) {
    when (dialog) {
        is FolderDialog.NameIt -> NameFolderDialog(dialog, onMain, onSafe)
        is FolderDialog.AlreadyIn -> AlreadyInDialog(dialog, onMain)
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
