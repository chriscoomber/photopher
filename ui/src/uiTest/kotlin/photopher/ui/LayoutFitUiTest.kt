package photopher.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import photopher.core.appearance.Appearance
import java.util.Locale
import java.util.stream.Stream

/**
 * Every screen state fits the smallest window (1024 x 640 at density 1) in all four appearance combinations:
 * its required controls are in view and no text is cut off.
 */
@OptIn(ExperimentalTestApi::class)
class LayoutFitUiTest {
    private var savedLocale: Locale = Locale.getDefault()

    @BeforeEach
    fun english() {
        savedLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun restoreLocale() = Locale.setDefault(savedLocale)

    @ParameterizedTest(name = "{0} in {1}")
    @MethodSource("everyCaseInEveryAppearance")
    fun `the layout fits at 1024 x 640`(case: FitCase, appearanceName: String, appearance: Appearance) =
        runDesktopComposeUiTest(FIT_WIDTH, FIT_HEIGHT) {
            val rig = case.build(this)
            showApp(rig, case.startOnWelcome, appearance)
            enterLevels(case)
            case.act(this, rig)
            awaitDrawn(case)
            assertRequiredControlsInView(case, includeUiTexts = true)
            assertNoTextClipped()
        }

    companion object {
        @JvmStatic
        fun everyCaseInEveryAppearance(): Stream<Arguments> =
            fitCases.flatMap { case -> appearanceCombinations.map { (name, appearance) -> Arguments.of(case, name, appearance) } }.stream()
    }
}
