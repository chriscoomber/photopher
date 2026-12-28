package photopher.ui.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import photopher.ui.dialogs.FolderDialogView
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.DialogHost
import photopher.ui.kit.GlowBackground
import photopher.ui.kit.KitButton
import photopher.ui.kit.KitText
import photopher.ui.kit.TextKind
import photopher.ui.kit.TickRow
import photopher.ui.kit.WelcomeColumn
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.welcome_choose_a_folder
import photopher.ui.strings.welcome_choose_a_folder_prompt
import photopher.ui.strings.welcome_choose_different_folder
import photopher.ui.strings.welcome_look_for_photos
import photopher.ui.strings.welcome_heading
import photopher.ui.strings.welcome_instruction
import photopher.ui.strings.welcome_lead
import photopher.ui.strings.welcome_not_now
import photopher.ui.strings.welcome_reassurance
import photopher.ui.strings.welcome_title
import photopher.ui.theme.Theme

/** The test tag of **Choose a different folder…** and **Choose a folder…**. */
const val CHOOSE_FOLDER_TAG = "chooseFolder"

/**
 * The first screen: what Photopher is, and the suggested folders to tick, with **Choose a different folder…** for
 * any other. With nothing to suggest it asks her to choose a folder; a folder she chose then shows as a ticked row
 * like any other. The naming dialog opens over it. Draws what [state] says and passes the user's actions to it; it
 * holds no logic of its own.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeScreen(state: WelcomeState) {
    LaunchedEffect(state) { state.load() }
    val view by state.view.collectAsState()
    val dialog by state.dialog.collectAsState()
    val spacing = Theme.spacing
    Box(Modifier.fillMaxSize()) {
        GlowBackground {
            WelcomeColumn {
                KitText(stringResource(Res.string.welcome_title), TextKind.DISPLAY)
                KitText(stringResource(Res.string.welcome_lead), TextKind.BODY, modifier = Modifier.padding(top = spacing.s2))
                KitText(stringResource(Res.string.welcome_reassurance), TextKind.BODY_SEMIBOLD)
                val ready = view as? WelcomeView.Ready ?: return@WelcomeColumn
                KitText(stringResource(Res.string.welcome_heading), TextKind.TITLE, modifier = Modifier.padding(top = spacing.s5))
                val instruction = if (ready.foundAny) Res.string.welcome_instruction else Res.string.welcome_choose_a_folder_prompt
                KitText(stringResource(instruction), TextKind.BODY, modifier = Modifier.padding(top = spacing.s2))
                if (!ready.hasSuggestions) {
                    FlowRow(
                        Modifier.padding(top = spacing.s5),
                        horizontalArrangement = Arrangement.spacedBy(spacing.s3),
                        verticalArrangement = Arrangement.spacedBy(spacing.s3),
                    ) {
                        KitButton(
                            stringResource(Res.string.welcome_choose_a_folder), ButtonKind.PRIMARY, tall = true,
                            modifier = Modifier.testTag(CHOOSE_FOLDER_TAG),
                        ) { state.chooseFolder() }
                        KitButton(stringResource(Res.string.welcome_not_now), ButtonKind.SECONDARY, onTint = true) { state.notNow() }
                    }
                    return@WelcomeColumn
                }
                Column(Modifier.padding(top = spacing.s4), verticalArrangement = Arrangement.spacedBy(spacing.s2)) {
                    for (row in ready.rows) {
                        TickRow(row.suggestion.name, row.suggestion.path.toString(), row.ticked) { state.toggle(row.suggestion.path) }
                    }
                }
                Box(Modifier.padding(top = spacing.s3)) {
                    KitButton(
                        stringResource(Res.string.welcome_choose_different_folder), ButtonKind.SECONDARY, onTint = true,
                        modifier = Modifier.testTag(CHOOSE_FOLDER_TAG),
                    ) { state.chooseFolder() }
                }
                FlowRow(
                    Modifier.padding(top = spacing.s5),
                    horizontalArrangement = Arrangement.spacedBy(spacing.s3),
                    verticalArrangement = Arrangement.spacedBy(spacing.s3),
                ) {
                    val ticked = ready.tickedCount
                    KitButton(
                        pluralStringResource(Res.plurals.welcome_look_for_photos, ticked, Formats.count(ticked)),
                        ButtonKind.PRIMARY, enabled = ready.mainButtonEnabled, tall = true,
                    ) { state.lookForPhotos() }
                    KitButton(stringResource(Res.string.welcome_not_now), ButtonKind.SECONDARY, onTint = true) { state.notNow() }
                }
            }
        }
        dialog?.let { open ->
            DialogHost(open) { FolderDialogView(open, state::confirmDialog, state::dismissDialog) }
        }
    }
}
