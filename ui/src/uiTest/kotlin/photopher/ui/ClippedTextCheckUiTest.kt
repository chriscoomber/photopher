package photopher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import photopher.core.appearance.Appearance
import photopher.ui.kit.KitText
import photopher.ui.kit.TextKind
import photopher.ui.theme.PhotopherTheme
import kotlin.test.Test
import kotlin.test.assertFailsWith

/** The layout checks must be able to fail: a text squeezed into a box too small for it is reported as cut off. */
@OptIn(ExperimentalTestApi::class)
class ClippedTextCheckUiTest {
    @Test
    fun `text squeezed into too small a box is reported as cut off`() = runDesktopComposeUiTest(FIT_WIDTH, FIT_HEIGHT) {
        setContent {
            PhotopherTheme(Appearance.DEFAULT) {
                Box(Modifier.size(width = 40.dp, height = 12.dp)) {
                    KitText("A sentence far too long for the little box it was given", TextKind.BODY)
                }
            }
        }
        waitForIdle()
        assertFailsWith<AssertionError> { assertNoTextClipped() }
    }

    @Test
    fun `text with room is not reported as cut off`() = runDesktopComposeUiTest(FIT_WIDTH, FIT_HEIGHT) {
        setContent { PhotopherTheme(Appearance.DEFAULT) { KitText("Plenty of room", TextKind.BODY) } }
        waitForIdle()
        assertNoTextClipped()
    }
}
