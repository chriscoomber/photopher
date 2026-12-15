package photopher.media.decode

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import photopher.core.photo.Orientation
import photopher.core.photo.PixelSize
import java.util.stream.Stream
import kotlin.test.Test
import kotlin.test.assertEquals

class OrientationMathTest {
    /**
     * Where the stored picture's four corners land once it is upright, for a stored 4 x 2 picture.
     * Written by hand from the EXIF definition of each code (where the first row and first column
     * of the stored data sit), never derived from [OrientationMath]: this is the independent guard.
     * Order: top-left, top-right, bottom-left, bottom-right of the stored picture.
     */
    companion object {
        @JvmStatic
        fun cornerTable(): Stream<Arguments> = Stream.of(
            Arguments.of(Orientation.NORMAL, listOf(0f to 0f, 4f to 0f, 0f to 2f, 4f to 2f)),
            Arguments.of(Orientation.MIRROR_HORIZONTAL, listOf(4f to 0f, 0f to 0f, 4f to 2f, 0f to 2f)),
            Arguments.of(Orientation.ROTATE_180, listOf(4f to 2f, 0f to 2f, 4f to 0f, 0f to 0f)),
            Arguments.of(Orientation.MIRROR_VERTICAL, listOf(0f to 2f, 4f to 2f, 0f to 0f, 4f to 0f)),
            Arguments.of(Orientation.TRANSPOSE, listOf(0f to 0f, 0f to 4f, 2f to 0f, 2f to 4f)),
            Arguments.of(Orientation.ROTATE_90_CW, listOf(2f to 0f, 2f to 4f, 0f to 0f, 0f to 4f)),
            Arguments.of(Orientation.TRANSVERSE, listOf(2f to 4f, 2f to 0f, 0f to 4f, 0f to 0f)),
            Arguments.of(Orientation.ROTATE_270_CW, listOf(0f to 4f, 0f to 0f, 2f to 4f, 2f to 0f)),
        )
    }

    @ParameterizedTest
    @MethodSource("cornerTable")
    fun `maps the four corners correctly for each orientation`(orientation: Orientation, expected: List<Pair<Float, Float>>) {
        val transform = OrientationMath.transform(orientation, width = 4, height = 2)
        val corners = listOf(0f to 0f, 4f to 0f, 0f to 2f, 4f to 2f)
        assertEquals(expected, corners.map { (x, y) -> transform.map(x, y) })
    }

    @Test
    fun `swaps the upright size for orientations five to eight`() {
        Orientation.entries.forEach { orientation ->
            val expected = if (orientation.exifCode >= 5) PixelSize(2, 4) else PixelSize(4, 2)
            assertEquals(expected, OrientationMath.orientedSize(4, 2, orientation), "orientation ${orientation.exifCode}")
        }
    }
}
