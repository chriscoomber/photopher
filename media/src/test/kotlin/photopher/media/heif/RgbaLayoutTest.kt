package photopher.media.heif

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RgbaLayoutTest {
    @Test
    fun `gives the packed size of a picture whose rows are padded`() {
        assertEquals(4 * 10 * 5, RgbaLayout.packedSize(width = 10, height = 5, stride = 64))
        assertEquals(4 * 10 * 5, RgbaLayout.packedSize(width = 10, height = 5, stride = 40))
    }

    @Test
    fun `refuses a picture too large for one array`() {
        assertNull(RgbaLayout.packedSize(width = 40_000, height = 40_000, stride = 160_000))
    }

    @Test
    fun `refuses a row stride shorter than the row`() {
        assertNull(RgbaLayout.packedSize(width = 10, height = 5, stride = 39))
    }

    @Test
    fun `refuses a zero or negative size`() {
        assertNull(RgbaLayout.packedSize(width = 0, height = 5, stride = 40))
        assertNull(RgbaLayout.packedSize(width = 10, height = 0, stride = 40))
        assertNull(RgbaLayout.packedSize(width = -10, height = 5, stride = 40))
        assertNull(RgbaLayout.packedSize(width = 10, height = -5, stride = 40))
    }

    @Test
    fun `refuses a source plane too large for one array even when the packed size fits`() {
        assertNull(RgbaLayout.packedSize(width = 10, height = 1_000_000, stride = Int.MAX_VALUE / 100))
    }
}
