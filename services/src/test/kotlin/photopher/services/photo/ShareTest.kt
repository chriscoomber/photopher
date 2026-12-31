package photopher.services.photo

import kotlinx.coroutines.test.runTest
import photopher.core.photo.PhotoId
import photopher.core.ports.Clipboard
import photopher.core.ports.ClipboardResult
import photopher.core.ports.RgbaPicture
import photopher.core.ports.TargetSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ShareTest {
    /** Gives [answer] for every photo and remembers what it was asked. */
    private class FakePictures(var answer: ImageResult) : PhotoPictures {
        val asked = mutableListOf<Pair<PhotoId, TargetSize>>()

        override suspend fun load(id: PhotoId, target: TargetSize): ImageResult {
            asked += id to target
            return answer
        }

        override fun prefetch(ids: List<PhotoId>, target: TargetSize) = error("copying never prefetches")
    }

    private class RecordingClipboard(var answer: ClipboardResult = ClipboardResult.Put) : Clipboard {
        val put = mutableListOf<RgbaPicture>()

        override suspend fun putImage(picture: RgbaPicture): ClipboardResult {
            put += picture
            return answer
        }
    }

    private val picture = pictureMarked(9)

    @Test
    fun `copies the photo to the clipboard as a picture of at most 24 megapixels`() = runTest {
        val pictures = FakePictures(ImageResult.Loaded(picture))
        val clipboard = RecordingClipboard()
        assertIs<CopyResult.Copied>(Share(pictures, clipboard).copy(PhotoId(3)))
        assertEquals(listOf<Pair<PhotoId, TargetSize>>(PhotoId(3) to TargetSize.AtMostPixels(24_000_000)), pictures.asked)
        assertEquals(listOf(picture), clipboard.put)
    }

    @Test
    fun `a damaged photo is not copied and the clipboard is left alone`() = runTest {
        val clipboard = RecordingClipboard()
        assertIs<CopyResult.Damaged>(Share(FakePictures(ImageResult.Damaged), clipboard).copy(PhotoId(3)))
        assertTrue(clipboard.put.isEmpty())
    }

    @Test
    fun `a photo whose file is not there is not copied, says so, and the clipboard is left alone`() = runTest {
        val clipboard = RecordingClipboard()
        assertIs<CopyResult.NotThere>(Share(FakePictures(ImageResult.NotThere), clipboard).copy(PhotoId(3)))
        assertTrue(clipboard.put.isEmpty())
    }

    @Test
    fun `a clipboard another program is holding is reported as busy`() = runTest {
        val clipboard = RecordingClipboard(ClipboardResult.Busy)
        assertIs<CopyResult.ClipboardBusy>(Share(FakePictures(ImageResult.Loaded(picture)), clipboard).copy(PhotoId(3)))
    }
}
