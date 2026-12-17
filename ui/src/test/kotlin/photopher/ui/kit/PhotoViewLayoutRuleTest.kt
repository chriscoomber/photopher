package photopher.ui.kit

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhotoViewLayoutRuleTest {
    @Test
    fun `a content area narrower than the switch width gets the narrow layout and the switch width itself the normal one`() {
        assertTrue(PhotoViewLayoutRule.isNarrow(contentWidth = 1047.dp, switchWidth = 1048.dp))
        assertFalse(PhotoViewLayoutRule.isNarrow(contentWidth = 1048.dp, switchWidth = 1048.dp))
        assertFalse(PhotoViewLayoutRule.isNarrow(contentWidth = 1688.dp, switchWidth = 1048.dp))
    }

    @Test
    fun `the photo area takes the height left after the buttons, the reason line and the message room`() {
        val height = PhotoViewLayoutRule.photoAreaHeight(
            viewport = 568.dp, buttonRow = 44.dp, reasonLine = 24.dp, messageRoom = 68.dp, minimum = 160.dp,
        )
        // 568 - (12 above + 12 + 44 + 8 + 24 + 12 + 68 + 16 below) = 372
        assertEquals(372.dp, height)
    }

    @Test
    fun `the photo area is never less than its minimum, however short the window`() {
        val height = PhotoViewLayoutRule.photoAreaHeight(
            viewport = 200.dp, buttonRow = 44.dp, reasonLine = 24.dp, messageRoom = 68.dp, minimum = 160.dp,
        )
        assertEquals(160.dp, height)
    }

    @Test
    fun `a details panel gets two columns only when each can be at least the column width`() {
        assertEquals(2, PhotoViewLayoutRule.detailsColumns(panelInnerWidth = 496.dp, columnMinWidth = 240.dp, columnGap = 16.dp))
        assertEquals(1, PhotoViewLayoutRule.detailsColumns(panelInnerWidth = 495.dp, columnMinWidth = 240.dp, columnGap = 16.dp))
    }
}
