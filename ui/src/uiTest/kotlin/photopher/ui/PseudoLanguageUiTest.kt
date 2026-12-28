package photopher.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import photopher.core.appearance.Appearance
import photopher.ui.kit.KitSemantics
import java.util.Locale
import java.util.stream.Stream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The pseudo-language (en-XA) makes every word of Photopher's own recognisable: each is in square brackets, longer,
 * and with accents. A text that is not bracketed was never translated; a layout that breaks with the longer words
 * would break in a real language too.
 */
@OptIn(ExperimentalTestApi::class)
class PseudoLanguageUiTest {
    private val pseudo = Locale.forLanguageTag("en-XA")

    private fun androidx.compose.ui.test.DesktopComposeUiTest.visibleTexts(): List<Pair<String, Boolean>> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().map { node ->
            node.config[SemanticsProperties.Text].joinToString("") { it.text } to (node.config.getOrNull(KitSemantics.UserData) == true)
        }

    @ParameterizedTest(name = "{0} in {1}")
    @MethodSource("everyCaseInEveryAppearance")
    fun `every word of the screen is in the pseudo-language and the layout still fits`(case: FitCase, appearanceName: String, appearance: Appearance) =
        withDefaultLocale(pseudo) {
            runDesktopComposeUiTest(FIT_WIDTH, FIT_HEIGHT) {
                val rig = case.build(this)
                showApp(rig, case.startOnWelcome, appearance)
                enterLevels(case)
                case.act(this, rig)
                awaitDrawn(case)

                val texts = visibleTexts()
                val own = texts.filter { !it.second }.map { it.first }
                assertTrue(own.isNotEmpty(), "no text of Photopher's own was found")
                val notBracketed = own.filterNot { it.startsWith("[") && it.endsWith("]") }
                assertEquals(emptyList(), notBracketed, "these texts are not in the pseudo-language")
                // The user's own words are left alone.
                val data = texts.filter { it.second }.map { it.first }
                assertTrue(data.none { it.startsWith("[") }, "user data was changed: $data")

                assertRequiredControlsInView(case, includeUiTexts = false)
                assertNoTextClipped()
            }
        }

    @Test
    fun `the pseudo-language run really uses the pseudo strings`(): Unit = withDefaultLocale(pseudo) {
        runDesktopComposeUiTest(FIT_WIDTH, FIT_HEIGHT) {
            val rig = Rig(tracking = FakeTracking(emptyList()))
            showApp(rig, startOnWelcome = true)
            // The welcome title as the pseudo-language generator writes it: accented, bracketed and padded with tildes.
            val pseudoTitle = "[W\u00e9l\u00e7\u00f3m\u00e9 t\u00f3 Ph\u00f3t\u00f3ph\u00e9r~~~~~~~~]"
            awaitUntil("the title") { shows(pseudoTitle) }
            assertFalse(shows("Welcome to Photopher"), "the real English title was shown")
        }
    }

    companion object {
        @JvmStatic
        fun everyCaseInEveryAppearance(): Stream<Arguments> =
            fitCases.flatMap { case -> appearanceCombinations.map { (name, appearance) -> Arguments.of(case, name, appearance) } }.stream()
    }
}
