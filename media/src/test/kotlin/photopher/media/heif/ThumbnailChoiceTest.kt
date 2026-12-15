package photopher.media.heif

import photopher.core.photo.PixelSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ThumbnailChoiceTest {
    @Test
    fun `picks the smallest thumbnail whose short side covers the size`() {
        val sizes = listOf(PixelSize(640, 480), PixelSize(160, 120), PixelSize(320, 240), PixelSize(320, 240))
        assertEquals(2, ThumbnailChoice.choose(sizes, 240))
    }

    @Test
    fun `picks none when every thumbnail is too small`() {
        assertNull(ThumbnailChoice.choose(listOf(PixelSize(160, 120), PixelSize(200, 239)), 240))
    }

    @Test
    fun `picks none when there are no thumbnails`() {
        assertNull(ThumbnailChoice.choose(emptyList(), 240))
    }
}
