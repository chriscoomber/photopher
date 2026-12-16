package photopher.media.decode

import photopher.core.photo.PixelSize
import kotlin.test.Test
import kotlin.test.assertEquals

class JpegScaleStepTest {
    @Test
    fun `chooses the smallest eighth that still reaches the target on both sides`() {
        // 4000 x 3000 to at least 320 x 240: 1/8 gives 500 x 375, which covers it.
        assertEquals(1, JpegScaleStep.eighths(4000, 3000, 320, 240))
        // At least 1000 x 750 needs 2/8; at least 1001 needs 3/8.
        assertEquals(2, JpegScaleStep.eighths(4000, 3000, 1000, 750))
        assertEquals(3, JpegScaleStep.eighths(4000, 3000, 1001, 750))
        // The tighter side decides.
        assertEquals(4, JpegScaleStep.eighths(4000, 3000, 100, 1500))
    }

    @Test
    fun `a picture just at the target is not scaled`() {
        assertEquals(8, JpegScaleStep.eighths(320, 240, 320, 240))
    }

    @Test
    fun `a picture smaller than the target decodes at full size`() {
        assertEquals(8, JpegScaleStep.eighths(100, 50, 480, 240))
    }

    @Test
    fun `scaled sizes round up as libjpeg-turbo does`() {
        assertEquals(PixelSize(501, 376), JpegScaleStep.scaledSize(4001, 3001, 1))
        assertEquals(PixelSize(4001, 3001), JpegScaleStep.scaledSize(4001, 3001, 8))
        assertEquals(PixelSize(1, 1), JpegScaleStep.scaledSize(3, 3, 1))
    }
}
