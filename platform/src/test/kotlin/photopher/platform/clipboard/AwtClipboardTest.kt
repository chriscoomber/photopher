package photopher.platform.clipboard

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import photopher.core.ports.ClipboardResult
import photopher.core.ports.RgbaPicture
import java.awt.Image
import java.awt.datatransfer.ClipboardOwner
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AwtClipboardTest {
    /** A private AWT clipboard (never the computer's) that refuses the first [busyTimes] attempts as Windows does when another program holds it. */
    private class TestClipboard(var busyTimes: Int = 0) : java.awt.datatransfer.Clipboard("test") {
        var attempts = 0

        override fun setContents(contents: Transferable, owner: ClipboardOwner?) {
            attempts++
            if (attempts <= busyTimes) throw IllegalStateException("cannot open system clipboard")
            super.setContents(contents, owner)
        }
    }

    /** Red, green, blue, white: a 2 x 2 picture, the last pixel half see-through. */
    private val picture = RgbaPicture(
        2, 2,
        byteArrayOf(-1, 0, 0, -1, 0, -1, 0, -1, 0, 0, -1, -1, -1, -1, -1, 0x80.toByte()),
    )

    @Test
    fun `the picture goes on as an opaque image with the same pixels`() = runTest {
        val system = TestClipboard()
        val result = AwtClipboard(StandardTestDispatcher(testScheduler), { system }).putImage(picture)
        assertIs<ClipboardResult.Put>(result)
        val image = system.getData(DataFlavor.imageFlavor) as Image
        val buffered = assertIs<BufferedImage>(image)
        assertFalse(buffered.colorModel.hasAlpha(), "an image with alpha would lose the JPEG form on the clipboard")
        assertEquals(listOf(0xFF0000, 0x00FF00, 0x0000FF, 0xFFFFFF), listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1).map { (x, y) -> buffered.getRGB(x, y) and 0xFFFFFF })
    }

    @Test
    fun `the picture is offered only as an image`() = runTest {
        val system = TestClipboard()
        AwtClipboard(StandardTestDispatcher(testScheduler), { system }).putImage(picture)
        val flavours = system.getContents(null).transferDataFlavors.toList()
        assertEquals(listOf(DataFlavor.imageFlavor), flavours)
    }

    @Test
    fun `a clipboard held for a moment by another program is tried again`() = runTest {
        val system = TestClipboard(busyTimes = 2)
        assertIs<ClipboardResult.Put>(AwtClipboard(StandardTestDispatcher(testScheduler), { system }).putImage(picture))
        assertEquals(3, system.attempts)
    }

    @Test
    fun `a clipboard that stays held is reported as busy after a few tries`() = runTest {
        val system = TestClipboard(busyTimes = 100)
        assertIs<ClipboardResult.Busy>(AwtClipboard(StandardTestDispatcher(testScheduler), { system }).putImage(picture))
        assertTrue(system.attempts in 2..10, "tried ${system.attempts} times")
    }
}
