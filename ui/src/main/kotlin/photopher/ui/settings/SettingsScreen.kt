package photopher.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.stringResource
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.KitButton
import photopher.ui.kit.KitText
import photopher.ui.kit.SettingsPage
import photopher.ui.kit.SettingsSection
import photopher.ui.kit.TextKind
import photopher.ui.kit.TextTone
import photopher.ui.strings.Res
import photopher.ui.strings.about_offline
import photopher.ui.strings.about_photopher
import photopher.ui.strings.full_window
import photopher.ui.strings.settings
import photopher.ui.strings.settings_explain_again
import photopher.ui.strings.settings_explanation_asked_for
import photopher.ui.strings.settings_explanation_not_shown
import photopher.ui.strings.settings_explanation_shown
import photopher.ui.theme.Theme

/** The test tag of **Show the explanation again**. */
const val EXPLAIN_AGAIN_TAG = "explainAgain"

/**
 * Settings: whether full window mode is explained, and what Photopher does with the internet. [bottomRoom] is kept free
 * for the message bar. [onButtonGone] is called when the button that asks for the explanation again is pressed, as it goes:
 * the caller takes the focus from it.
 */
@Composable
fun SettingsScreen(state: SettingsState, bottomRoom: Dp, onButtonGone: () -> Unit) {
    val explanation by state.explanation.collectAsState()
    SettingsPage(stringResource(Res.string.settings), bottomRoom) {
        SettingsSection(stringResource(Res.string.full_window)) {
            val words = when (explanation) {
                ExplanationChoice.SHOWN -> Res.string.settings_explanation_shown
                ExplanationChoice.NOT_SHOWN -> Res.string.settings_explanation_not_shown
                ExplanationChoice.JUST_ASKED_FOR -> Res.string.settings_explanation_asked_for
            }
            KitText(stringResource(words), TextKind.BODY, TextTone.MUTED)
            if (explanation == ExplanationChoice.NOT_SHOWN) {
                KitButton(
                    stringResource(Res.string.settings_explain_again), ButtonKind.SECONDARY,
                    // With the section's own gap, 12 under the line.
                    modifier = Modifier.padding(top = Theme.spacing.s2).testTag(EXPLAIN_AGAIN_TAG),
                ) {
                    state.explainAgain()
                    onButtonGone()
                }
            }
        }
        SettingsSection(stringResource(Res.string.about_photopher)) { KitText(stringResource(Res.string.about_offline), TextKind.BODY) }
    }
}
