package photopher.services.review

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import photopher.core.files.FileResult
import photopher.core.grouping.Grouping
import photopher.core.library.FolderNode
import photopher.core.library.LibrarySnapshot
import photopher.core.library.TrackedFolder
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.ImageLocation
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.LeftOutImage
import photopher.core.ports.TargetSize
import photopher.services.photo.FakePhotoCatalog
import photopher.services.photo.FakePhotoDecoder
import photopher.services.photo.FakePhotoFiles
import photopher.services.photo.FakePhotoMetadata
import photopher.services.photo.ImageResult
import photopher.services.photo.PictureReader
import photopher.services.photo.photoBytes
import photopher.services.photo.photoPath
import photopher.services.photo.pictureMarked
import java.nio.file.Path
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ReviewTest {
    private val drive = DriveIdentity("D")
    private val catalog = FakePhotoCatalog()
    private val files = FakePhotoFiles()
    private val decoder = FakePhotoDecoder()
    private val folders = linkedMapOf<FolderId, FolderNode>()
    private val tracked = mutableListOf<TrackedFolder>()
    private val target = TargetSize.FitWithin(800, 600)

    private fun review(dispatcher: CoroutineDispatcher) = Review(
        catalog,
        MutableStateFlow(LibrarySnapshot(1, emptyMap(), folders, tracked)),
        Grouping(Locale.ENGLISH),
        Locale.ENGLISH,
        PictureReader(catalog, files, FakePhotoMetadata(), decoder),
        dispatcher,
    )

    private fun folder(id: Long, path: String, parent: Long? = null) {
        folders[FolderId(id)] = FolderNode(FolderId(id), drive, path, UpperCaseUtf16PathKeys.keyOf(path), parent?.let(::FolderId))
    }

    private fun track(id: Long, path: String, name: String, reachedByOuter: Boolean = false) {
        tracked += TrackedFolder(TrackedFolderId(id), drive, path, UpperCaseUtf16PathKeys.keyOf(path), name, reachedByOuter)
    }

    private fun leftOut(id: Long, folder: Long, name: String, path: String = folders.getValue(FolderId(folder)).path) {
        catalog.leftOut += LeftOutImage(PhotoId(id), FolderId(folder), ImageLocation(drive, path, name))
    }

    private fun lists(check: suspend (List<LeftOutFolder>) -> Unit) = runTest {
        check(review(StandardTestDispatcher(testScheduler)).leftOut())
    }

    // ---- The list ----

    @Test
    fun `nothing left out gives an empty list`() {
        lists { assertEquals(emptyList(), it) }
    }

    @Test
    fun `images are listed under the folder that directly holds them, with its heading and full place`() {
        track(1, "C:\\Pics", "Pictures")
        folder(1, "C:\\Pics"); folder(2, "C:\\Pics\\WhatsApp", 1); folder(3, "C:\\Pics\\WhatsApp\\Sent", 2)
        leftOut(10, 3, "a.png"); leftOut(11, 1, "b.png")
        lists { list ->
            assertEquals(
                listOf(
                    LeftOutFolder(FolderId(1), "Pictures", "C:\\Pics", listOf(LeftOutItem(PhotoId(11), "b.png"))),
                    LeftOutFolder(FolderId(3), "Pictures › WhatsApp › Sent", "C:\\Pics\\WhatsApp\\Sent", listOf(LeftOutItem(PhotoId(10), "a.png"))),
                ),
                list,
            )
        }
    }

    @Test
    fun `folders are in A to Z order of their headings, sub-folders right after the folder that holds them`() {
        track(1, "C:\\B", "Pictures"); track(2, "C:\\A", "Pictures 2"); track(3, "C:\\C", "albums")
        folder(1, "C:\\B"); folder(2, "C:\\B\\Trip 10", 1); folder(3, "C:\\B\\Trip 2", 1); folder(4, "C:\\A"); folder(5, "C:\\C")
        (1L..5).forEach { leftOut(10 + it, it, "x.png") }
        lists { list ->
            assertEquals(listOf("albums", "Pictures", "Pictures › Trip 2", "Pictures › Trip 10", "Pictures 2"), list.map { it.heading })
        }
    }

    @Test
    fun `folders with the same heading are in order of their place`() {
        track(1, "D:\\Pics", "Pictures"); track(2, "C:\\Pics", "Pictures")
        folder(1, "D:\\Pics"); folder(2, "C:\\Pics")
        leftOut(10, 1, "x.png"); leftOut(11, 2, "x.png")
        lists { list -> assertEquals(listOf("C:\\Pics", "D:\\Pics"), list.map { it.place }) }
    }

    @Test
    fun `the images of a folder are by file name, A to Z, numbers by value`() {
        track(1, "C:\\Pics", "Pictures")
        folder(1, "C:\\Pics")
        listOf("icon 10.png", "Icon 2.png", "banner.png", "élan.png", "face.png").forEachIndexed { i, name -> leftOut(i + 1L, 1, name) }
        lists { list ->
            assertEquals(listOf("banner.png", "élan.png", "face.png", "Icon 2.png", "icon 10.png"), list.single().images.map { it.fileName })
        }
    }

    @Test
    fun `a folder inside a hidden folder of another tracked folder starts with its own name`() {
        track(1, "C:\\Pics", "Pictures"); track(2, "C:\\Pics\\Private\\Wedding", "Wedding")
        folder(1, "C:\\Pics"); folder(2, "C:\\Pics\\Private\\Wedding"); folder(3, "C:\\Pics\\Private\\Wedding\\Sent", 2)
        leftOut(10, 3, "x.png")
        lists { list -> assertEquals("Wedding › Sent", list.single().heading) }
    }

    @Test
    fun `a folder the library doesn't know yet is headed by its real name`() {
        leftOut(10, 77, "x.png", path = "C:\\Somewhere\\New")
        lists { list -> assertEquals("New", list.single().heading) }
    }

    @Test
    fun `listing opens no image, and a catalog that can't be read is thrown to the caller`() = runTest {
        track(1, "C:\\Pics", "Pictures")
        folder(1, "C:\\Pics")
        leftOut(10, 1, "x.png")
        val review = review(StandardTestDispatcher(testScheduler))
        review.leftOut()
        assertTrue(files.reads.isEmpty())
        catalog.failWith = IllegalStateException("broken catalog")
        assertFailsWith<IllegalStateException> { review.leftOut() }
    }

    @Test
    fun `the images to keep are listed too, in the places they would have if they still waited`() {
        track(1, "C:\\Pics", "Pictures")
        folder(1, "C:\\Pics"); folder(2, "C:\\Pics\\Albums", 1)
        leftOut(10, 1, "a.png"); leftOut(12, 1, "c.png")
        catalog.marked += LeftOutImage(PhotoId(11), FolderId(1), ImageLocation(drive, "C:\\Pics", "b.png"))
        catalog.marked += LeftOutImage(PhotoId(20), FolderId(2), ImageLocation(drive, "C:\\Pics\\Albums", "z.png"))
        runTest {
            val list = review(StandardTestDispatcher(testScheduler)).leftOut(keep = setOf(PhotoId(11), PhotoId(20)))
            assertEquals(listOf("Pictures" to listOf(10L, 11L, 12L), "Pictures › Albums" to listOf(20L)), list.map { it.heading to it.images.map { image -> image.id.value } })
        }
        lists { list -> assertEquals(listOf(10L, 12L), list.single().images.map { it.id.value }) }
    }

    // ---- Showing one ----

    @Test
    fun `showing reads the file as it is now, turns it the right way up and scales it to the size asked for`() = runTest {
        catalog.add(5, "x.jpg")
        files.put(photoPath("x.jpg"), photoBytes(orientationCode = 6, marker = 9))
        val shown = review(StandardTestDispatcher(testScheduler)).show(PhotoId(5), target)
        assertEquals(ImageResult.Loaded(pictureMarked(9)), shown)
        assertEquals(Orientation.ROTATE_90_CW to target, decoder.calls.single().let { it.orientation to it.target })
    }

    @Test
    fun `showing the same image again reads it again, as nothing is kept`() = runTest {
        catalog.add(5, "x.jpg")
        files.put(photoPath("x.jpg"), photoBytes(1, 9))
        val review = review(StandardTestDispatcher(testScheduler))
        review.show(PhotoId(5), target)
        review.show(PhotoId(5), target)
        assertEquals(2, files.readsOf(photoPath("x.jpg")))
    }

    @Test
    fun `an image that can't be read or decoded now can't be shown, and one with no file, or that the catalog no longer has, is said not to be there`() = runTest {
        val review = review(StandardTestDispatcher(testScheduler))
        catalog.add(1, "damaged.jpg"); files.put(photoPath("damaged.jpg"), photoBytes(1, 0))
        catalog.add(2, "gone.jpg")
        catalog.add(3, "refused.jpg"); files.fail(photoPath("refused.jpg"), FileResult.NotAllowed)
        for (id in listOf(1L, 3L)) assertEquals(ImageResult.Damaged, review.show(PhotoId(id), target), "image $id")
        for (id in listOf(2L, 4L)) assertEquals(ImageResult.NotThere, review.show(PhotoId(id), target), "image $id")
    }
}
