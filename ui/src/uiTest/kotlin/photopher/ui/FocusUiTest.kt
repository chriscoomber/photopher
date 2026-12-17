package photopher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import photopher.core.ports.KnownFolderKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** When the focus ring shows: only after the keyboard has been used, never after the mouse. */
@OptIn(ExperimentalTestApi::class)
class FocusUiTest {
    private val suggestions = listOf(
        suggestionOf("Pictures", KnownFolderKind.PICTURES),
        suggestionOf("Desktop", KnownFolderKind.DESKTOP),
    )

    // The ring is 3 px wide and starts 2 px outside the row, so the pixel 3 px left of the row's edge is in it.
    private val ringColour = Color(0xFF1A1D21)

    private fun androidx.compose.ui.test.DesktopComposeUiTest.pixelBesideRow(index: Int): Color {
        val bounds = onAllNodes(isToggleable())[index].getUnclippedBoundsInRoot()
        val map = onRoot().captureToImage().toPixelMap()
        return map[(bounds.left.value - 3).toInt(), ((bounds.top.value + bounds.bottom.value) / 2).toInt()]
    }

    @Test
    fun `no ring shows before any key is pressed`() = runDesktopComposeUiTest(1024, 640) {
        showApp(Rig(tracking = FakeTracking(suggestions)), startOnWelcome = true)
        waitForIdle()
        assertNotEquals(ringColour, pixelBesideRow(0))
    }

    @Test
    fun `a first Tab right after start moves focus to the first row`() = runDesktopComposeUiTest(1024, 640) {
        showApp(Rig(tracking = FakeTracking(suggestions)), startOnWelcome = true)
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        onAllNodes(isToggleable())[0].assertIsFocused()
    }

    @Test
    fun `a first Tab right after start makes the focus ring visible`() = runDesktopComposeUiTest(1024, 640) {
        showApp(Rig(tracking = FakeTracking(suggestions)), startOnWelcome = true)
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        assertEquals(ringColour, pixelBesideRow(0), "the first row has focus but no ring is drawn round it")
    }

    @Test
    fun `a second Tab shows the ring on the second row`() = runDesktopComposeUiTest(1024, 640) {
        showApp(Rig(tracking = FakeTracking(suggestions)), startOnWelcome = true)
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.Tab); pressKey(Key.Tab) }
        waitForIdle()
        onAllNodes(isToggleable())[1].assertIsFocused()
        assertEquals(ringColour, pixelBesideRow(1))
    }

    @Test
    fun `a mouse press hides the ring again`() = runDesktopComposeUiTest(1024, 640) {
        showApp(Rig(tracking = FakeTracking(suggestions)), startOnWelcome = true)
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.Tab); pressKey(Key.Tab) }
        waitForIdle()
        onNodeWithText("Pictures").performClick()
        waitForIdle()
        assertNotEquals(ringColour, pixelBesideRow(0))
        assertNotEquals(ringColour, pixelBesideRow(1))
    }
}
