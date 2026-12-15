package photopher.media.heif

import photopher.media.RealHeif
import photopher.media.heif.bindings.Libheif
import java.lang.foreign.MemorySegment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LibheifBuildTest {
    @Test
    fun `the bundled libheif has an HEVC decoder and no encoder`() {
        val decoder = RealHeif.decoder
        assertTrue(decoder.hasHevcDecoder(), "the bundled libheif must be able to decode HEVC")
        assertFalse(decoder.hasHevcEncoder(), "the bundled libheif must have no HEVC encoder")
        // Ask for the list of HEVC encoders directly: there must be none.
        val encoders = Libheif.heif_get_encoder_descriptors(Libheif.heif_compression_HEVC(), MemorySegment.NULL, MemorySegment.NULL, 0)
        assertEquals(0, encoders)
    }
}
