package photopher.ui.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import photopher.ui.kit.ButtonKind
import photopher.ui.kit.GlowBackground
import photopher.ui.kit.KitButton
import photopher.ui.kit.KitText
import photopher.ui.kit.TextKind
import photopher.ui.kit.TickRow
import photopher.ui.kit.WelcomeColumn
import photopher.ui.strings.Formats
import photopher.ui.strings.Res
import photopher.ui.strings.welcome_look_for_photos
import photopher.ui.strings.welcome_heading
import photopher.ui.strings.welcome_instruction
import photopher.ui.strings.welcome_lead
import photopher.ui.strings.welcome_not_now
import photopher.ui.strings.welcome_reassurance
import photopher.ui.strings.welcome_title
import photopher.ui.theme.Theme

/**
 * The first screen: what Photopher is, and the suggested folders to tick. Draws what [state] says and passes
 * the user's actions to it; it holds no logic of its own.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeScreen(state: WelcomeState) {
    LaunchedEffect(state) { state.load() }
    val view by state.view.collectAsState()
    val spacing = Theme.spacing
    GlowBackground {
        WelcomeColumn {
            KitText(stringResource(Res.string.welcome_title), TextKind.DISPLAY)
            KitText(stringResource(Res.string.welcome_lead), TextKind.BODY, modifier = Modifier.padding(top = spacing.s2))
            KitText(stringResource(Res.string.welcome_reassurance), TextKind.BODY_SEMIBOLD)
            val ready = view as? WelcomeView.Ready ?: return@WelcomeColumn
            if (!ready.hasSuggestions) {
                FlowRow(Modifier.padding(top = spacing.s5)) {
                    KitButton(stringResource(Res.string.welcome_not_now), ButtonKind.SECONDARY, onTint = true) { state.notNow() }
                }
                return@WelcomeColumn
            }
            KitText(stringResource(Res.string.welcome_heading), TextKind.TITLE, modifier = Modifier.padding(top = spacing.s5))
            KitText(stringResource(Res.string.welcome_instruction), TextKind.BODY, modifier = Modifier.padding(top = spacing.s2))
            Column(Modifier.padding(top = spacing.s4), verticalArrangement = Arrangement.spacedBy(spacing.s2)) {
                for (row in ready.rows) {
                    TickRow(row.suggestion.name, row.suggestion.path.toString(), row.ticked) { state.toggle(row.suggestion.path) }
                }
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
}
