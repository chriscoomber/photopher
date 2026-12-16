package photopher.ui.browse

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import photopher.ui.RecordingDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SkiaPreviewDecoderTest {
    private fun fixture(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/photopher/ui/browse/$name")) { "Missing fixture $name" }
            .use { it.readBytes() }

    @Test
    fun `decodes a stored preview to an image of its size`() = runTest {
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val decoder = SkiaPreviewDecoder(cpu)
        val square = assertNotNull(decoder.decode(fixture("preview-240x240.jpg")))
        assertEquals(240, square.width)
        assertEquals(240, square.height)
        val wide = assertNotNull(decoder.decode(fixture("preview-120x80.jpg")))
        assertEquals(120, wide.width)
        assertEquals(80, wide.height)
    }

    @Test
    fun `gives nothing for bytes that are not an image`() = runTest {
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        val decoder = SkiaPreviewDecoder(cpu)
        assertNull(decoder.decode("this is not a picture".toByteArray()))
    }

    @Test
    fun `decodes on the CPU dispatcher`() = runTest {
        val cpu = RecordingDispatcher(StandardTestDispatcher(testScheduler))
        SkiaPreviewDecoder(cpu).decode(fixture("preview-240x240.jpg"))
        assertTrue(cpu.dispatchCount > 0, "The decode never went through the CPU dispatcher")
    }
}
