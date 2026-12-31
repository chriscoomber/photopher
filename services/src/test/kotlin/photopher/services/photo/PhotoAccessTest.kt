package photopher.services.photo

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import photopher.core.files.FileResult
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoId
import photopher.core.ports.TargetSize
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PhotoAccessTest {
    private val catalog = FakePhotoCatalog()
    private val files = FakePhotoFiles()
    private val decoder = FakePhotoDecoder()
    private val view = TargetSize.FitWithin(1920, 1080)

    private fun TestScope.access() = PhotoAccess(PictureReader(catalog, files, FakePhotoMetadata(), decoder), files, backgroundScope)

    /** Photo [id] is "p[id].jpg", its bytes upright and marked with [marker]. */
    private fun photo(id: Long, marker: Int = id.toInt(), orientationCode: Int = 1, modifiedAt: Long = 1) {
        catalog.add(id, "p$id.jpg")
        files.put(photoPath("p$id.jpg"), photoBytes(orientationCode, marker), modifiedAt)
    }

    private fun readsOf(id: Long) = files.readsOf(photoPath("p$id.jpg"))

    private fun ids(vararg values: Long) = values.map { PhotoId(it) }

    private fun assertLoadedMarked(marker: Int, result: ImageResult) {
        assertEquals(pictureMarked(marker.toByte()), assertIs<ImageResult.Loaded>(result).picture)
    }

    // ---- Loading ----

    @Test
    fun `loads the file as it is now, turned by the orientation read from the file itself`() = runTest {
        photo(1, marker = 5, orientationCode = 6)
        val result = access().load(PhotoId(1), view)
        assertLoadedMarked(5, result)
        val call = decoder.calls.single()
        assertEquals(Orientation.ROTATE_90_CW, call.orientation)
        assertEquals(view, call.target)
    }

    @Test
    fun `a file whose details can't be read now is still shown, as it is stored`() = runTest {
        photo(1, marker = 5, orientationCode = 0)
        assertLoadedMarked(5, access().load(PhotoId(1), view))
        assertEquals(Orientation.NORMAL, decoder.calls.single().orientation)
    }

    @Test
    fun `every problem reading a file that is there gives damaged`() = runTest {
        val problems = listOf(FileResult.NotAllowed, FileResult.Refused, FileResult.Failed("disk error"))
        for (problem in problems) {
            photo(1)
            files.fail(photoPath("p1.jpg"), problem)
            assertIs<ImageResult.Damaged>(access().load(PhotoId(1), view), "for $problem")
        }
        assertTrue(decoder.calls.isEmpty(), "nothing was there to decode")
    }

    @Test
    fun `a picture that can't be decoded gives damaged`() = runTest {
        photo(1, marker = 0)
        assertIs<ImageResult.Damaged>(access().load(PhotoId(1), view))
    }

    @Test
    fun `a file that is not there, or is stored only online, is said not to be there, and the online one is not opened`() = runTest {
        photo(1); photo(2)
        files.fail(photoPath("p1.jpg"), FileResult.Absent)
        files.onlineOnly.add(photoPath("p2.jpg"))
        assertIs<ImageResult.NotThere>(access().load(PhotoId(1), view))
        assertIs<ImageResult.NotThere>(access().load(PhotoId(2), view))
        assertTrue(decoder.calls.isEmpty())
    }

    @Test
    fun `a photo the catalog no longer has is said not to be there`() = runTest {
        assertIs<ImageResult.NotThere>(access().load(PhotoId(99), view))
    }

    @Test
    fun `an unexpected failure reading the catalog is passed on, not shown as a damaged photo`() = runTest {
        photo(1)
        catalog.failWith = IOException("the catalog broke")
        assertFailsWith<IOException> { access().load(PhotoId(1), view) }
    }

    // ---- Prefetching ----

    @Test
    fun `a prefetched neighbour opens without reading or decoding its file again`() = runTest {
        photo(1); photo(2); photo(3)
        val access = access()
        access.load(PhotoId(2), view)
        access.prefetch(ids(1, 3), view)
        runCurrent()
        assertEquals(3, decoder.calls.size)

        assertLoadedMarked(3, access.load(PhotoId(3), view))
        assertEquals(1, readsOf(3))
        assertEquals(3, decoder.calls.size)
    }

    @Test
    fun `a prefetched picture is not used once its file has changed, so the file opens as it is now`() = runTest {
        photo(1); photo(2)
        val access = access()
        access.prefetch(ids(2), view)
        runCurrent()
        files.put(photoPath("p2.jpg"), photoBytes(1, 42), modifiedAt = 99)

        assertLoadedMarked(42, access.load(PhotoId(2), view))
        assertEquals(2, readsOf(2))
    }

    @Test
    fun `a prefetched photo whose file has gone since is said not to be there, although its picture was kept`() = runTest {
        photo(1)
        val access = access()
        access.prefetch(ids(1), view)
        runCurrent()
        files.fail(photoPath("p1.jpg"), FileResult.Absent)
        assertIs<ImageResult.NotThere>(access.load(PhotoId(1), view))
    }

    @Test
    fun `a picture kept in memory is not used once its file is stored only online, or a link is in its place`() = runTest {
        val changes = listOf<(java.nio.file.Path) -> Unit>({ files.onlineOnly.add(it) }, { files.links.add(it) })
        for (change in changes) {
            photo(1); photo(2)
            files.onlineOnly.clear()
            val access = access()
            // Photo 1 was the last one viewed, photo 2 its neighbour read ahead. Neither's size or time changes.
            access.load(PhotoId(1), view)
            access.prefetch(ids(2), view)
            runCurrent()
            for (id in 1L..2) {
                change(photoPath("p$id.jpg"))
                assertIs<ImageResult.NotThere>(access.load(PhotoId(id), view), "photo $id")
            }
        }
    }

    @Test
    fun `a neighbour that could not be read ahead is read afresh when it is opened, as its file may be there by then`() = runTest {
        photo(1); photo(2)
        files.onlineOnly.add(photoPath("p1.jpg"))
        files.fail(photoPath("p2.jpg"), FileResult.NotAllowed)
        val access = access()
        access.prefetch(ids(1, 2), view)
        runCurrent()
        files.onlineOnly.clear()
        files.put(photoPath("p2.jpg"), photoBytes(1, 2))
        assertLoadedMarked(1, access.load(PhotoId(1), view))
        assertLoadedMarked(2, access.load(PhotoId(2), view))
    }

    @Test
    fun `opening a photo whose prefetch is still running waits for it instead of decoding twice`() = runTest {
        photo(1)
        val gate = CompletableDeferred<Unit>()
        decoder.gate = gate
        val access = access()
        access.prefetch(ids(1), view)
        runCurrent()
        val opening = async { access.load(PhotoId(1), view) }
        runCurrent()
        gate.complete(Unit)

        assertLoadedMarked(1, opening.await())
        assertEquals(1, decoder.calls.size)
        assertEquals(1, readsOf(1))
    }

    @Test
    fun `a new prefetch stops and forgets the photos that are no longer neighbours`() = runTest {
        photo(1); photo(2); photo(3); photo(4)
        decoder.gate = CompletableDeferred()
        val access = access()
        access.prefetch(ids(1, 2), view)
        runCurrent()
        access.prefetch(ids(3, 4), view)
        runCurrent()
        assertEquals(2, decoder.cancelled, "the decodes of photos 1 and 2 were not stopped")

        decoder.gate = null
        assertLoadedMarked(1, access.load(PhotoId(1), view))
        assertEquals(2, readsOf(1), "photo 1 was still kept")
    }

    @Test
    fun `the photo on screen and its two neighbours are kept, and no more`() = runTest {
        for (id in 1L..5L) photo(id)
        val access = access()
        access.load(PhotoId(2), view)
        access.prefetch(ids(1, 3), view)
        runCurrent()
        // Next: photo 3 comes from the prefetch, then its neighbours are 2 (still kept) and 4.
        access.load(PhotoId(3), view)
        access.prefetch(ids(2, 4), view)
        runCurrent()
        assertEquals(1, readsOf(2), "photo 2 was decoded again although it was kept")

        // Photo 1 is no longer a neighbour of the photo on screen, so it was let go.
        access.load(PhotoId(1), view)
        assertEquals(2, readsOf(1))
    }

    @Test
    fun `a picture asked for at another size is decoded afresh and not kept`() = runTest {
        photo(1); photo(2)
        val access = access()
        access.prefetch(ids(1, 2), view)
        runCurrent()
        val copySize = TargetSize.AtMostPixels(24_000_000)

        access.load(PhotoId(1), copySize)
        access.load(PhotoId(1), copySize)
        assertEquals(3, readsOf(1), "each copy-size load reads the file")
        assertEquals(copySize, decoder.calls.last().target)
        // The view's pictures are still there.
        access.load(PhotoId(2), view)
        assertEquals(1, readsOf(2))
    }
}
