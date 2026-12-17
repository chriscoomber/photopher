package photopher.platform.clipboard

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.RgbaPicture
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt

/**
 * The computer's clipboard through AWT. A picture goes on as an **opaque** image offered only as
 * [DataFlavor.imageFlavor]: on Windows AWT then publishes it as PNG, JPEG (JFIF) and a device-independent bitmap,
 * and Windows adds its own bitmap and metafile forms, which is what email, word processors and chat programs paste.
 * An image with an alpha channel would lose the JPEG form (checked on the development machine).
 *
 * AWT converts the picture to every form at once, so putting a 24 megapixel picture on takes a few seconds; it runs
 * on [io]. When another program holds the clipboard, AWT throws [IllegalStateException]: that is tried again
 * [ATTEMPTS] times, [RETRY_MILLIS] apart, then reported as [ClipboardResult.Busy]. Any other failure is thrown.
 *
 * @param system the AWT clipboard to use; the computer's own by default (tests pass a private one)
 */
class AwtClipboard(
    private val io: CoroutineDispatcher,
    private val system: () -> java.awt.datatransfer.Clipboard = { Toolkit.getDefaultToolkit().systemClipboard },
) : Clipboard {
    override suspend fun putImage(picture: RgbaPicture): ClipboardResult = withContext(io) {
        val contents = PictureTransfer(opaqueImageOf(picture))
        repeat(ATTEMPTS) { attempt ->
            try {
                system().setContents(contents, null)
                return@withContext ClipboardResult.Put
            } catch (_: IllegalStateException) {
                if (attempt < ATTEMPTS - 1) delay(RETRY_MILLIS)
            }
        }
        ClipboardResult.Busy
    }

    /** The clipboard contents: one image, offered only as an image. */
    private class PictureTransfer(private val image: Image) : Transferable {
        override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.imageFlavor)

        override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.imageFlavor

        override fun getTransferData(flavor: DataFlavor): Any {
            if (!isDataFlavorSupported(flavor)) throw UnsupportedFlavorException(flavor)
            return image
        }
    }

    companion object {
        /** How many times a held clipboard is tried, in all. */
        const val ATTEMPTS = 5

        /** The wait between tries: five tries span about half a second. */
        const val RETRY_MILLIS = 100L

        /**
         * [picture] as an opaque RGB image, alpha dropped. The decoder has already drawn every picture on white, so
         * nothing is lost.
         */
        fun opaqueImageOf(picture: RgbaPicture): BufferedImage {
            val image = BufferedImage(picture.width, picture.height, BufferedImage.TYPE_INT_RGB)
            val pixels = (image.raster.dataBuffer as DataBufferInt).data
            val rgba = picture.rgba
            for (i in pixels.indices) {
                val at = i * 4
                pixels[i] = ((rgba[at].toInt() and 0xFF) shl 16) or ((rgba[at + 1].toInt() and 0xFF) shl 8) or (rgba[at + 2].toInt() and 0xFF)
            }
            return image
        }
    }
}
