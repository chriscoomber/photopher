package photopher.core.photo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OrientationTest {
    @Test
    fun `maps each EXIF code from one to eight to its orientation`() {
        val expected = listOf(
            Orientation.NORMAL, Orientation.MIRROR_HORIZONTAL, Orientation.ROTATE_180, Orientation.MIRROR_VERTICAL,
            Orientation.TRANSPOSE, Orientation.ROTATE_90_CW, Orientation.TRANSVERSE, Orientation.ROTATE_270_CW,
        )
        expected.forEachIndexed { index, orientation -> assertEquals(orientation, Orientation.fromExifCode(index + 1)) }
    }

    @Test
    fun `treats a missing or out-of-range code as normal`() {
        listOf(null, 0, 9, -1, 255).forEach { assertEquals(Orientation.NORMAL, Orientation.fromExifCode(it)) }
    }

    @Test
    fun `swaps width and height only for codes five to eight`() {
        Orientation.entries.forEach { assertEquals(it.exifCode >= 5, it.swapsWidthAndHeight) }
        assertFalse(Orientation.ROTATE_180.swapsWidthAndHeight)
        assertTrue(Orientation.ROTATE_90_CW.swapsWidthAndHeight)
    }
}
