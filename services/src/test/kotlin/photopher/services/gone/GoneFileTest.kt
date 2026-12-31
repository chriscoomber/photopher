package photopher.services.gone

import kotlinx.coroutines.test.runTest
import photopher.core.files.FileResult
import photopher.core.library.TrackedFolder
import photopher.core.photo.Camera
import photopher.core.photo.Fingerprint
import photopher.core.photo.ImageFormat
import photopher.core.photo.Orientation
import photopher.core.photo.PhotoDetails
import photopher.core.photo.PhotoId
import photopher.core.photo.Presence
import photopher.core.photo.Verdict
import photopher.core.place.DriveIdentity
import photopher.core.place.ImageLocation
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.DriveDetails
import photopher.core.ports.ImageAtLocation
import photopher.core.ports.ImageRecord
import photopher.core.ports.SaveResult
import photopher.services.scan.FakeCatalog
import photopher.services.scan.FakeDrives
import photopher.services.scan.FakeTree
import photopher.services.scan.Reachability
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GoneFileTest {
    private val pictures: Path = Paths.get("").toAbsolutePath().resolve("gone-file-test").resolve("Pictures")
    private val wedding: Path = pictures.resolve("Wedding")
    private val drive = DriveIdentity("test-drive")
    private val tree = FakeTree()
    private val drives = FakeDrives()
    private val catalog = FakeCatalog()
    private val gone = GoneFile(catalog, catalog, tree, Reachability(tree, drives), UpperCaseUtf16PathKeys)

    /** Whatever a test is about, no file may be opened and no folder listed. */
    @AfterTest
    fun `nothing was opened`() {
        assertEquals(emptyList(), tree.reads.toList())
        assertEquals(emptyList(), tree.lists.toList())
    }

    private fun track(id: Long, folder: Path, reachedByOuter: Boolean = false) = catalog.seedTracked(
        TrackedFolder(TrackedFolderId(id), drive, folder.toString(), UpperCaseUtf16PathKeys.keyOf(folder.toString()), folder.fileName.toString(), reachedByOuter),
    )

    private val record = ImageRecord(ImageFormat.JPEG, Fingerprint(1, 1), PhotoDetails(null, Camera.NOT_RECORDED, Orientation.NORMAL, null), 1, Verdict.PHOTO)

    /** An image in the catalog at [folder]\[name]; its file is there only when a test makes it. */
    private suspend fun image(folder: Path, name: String): PhotoId {
        val item = ImageAtLocation(ImageLocation(drive, folder.toString(), name), record)
        return (catalog.putImagesAt(pictures.toString(), listOf(item)) as SaveResult.Ok).value.single()
    }

    private fun presenceOf(id: PhotoId) = checkNotNull(catalog.rowById(id)).presence

    private suspend fun assertLeftAlone(expected: GoneResult, id: PhotoId) {
        assertEquals(SaveResult.Ok(expected), gone.markGone(id))
        assertEquals(Presence.PRESENT, presenceOf(id))
    }

    @Test
    fun `an image whose file is not there is taken out, by its name, and no other image is looked at`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "One.jpg")
        val other = image(pictures, "Two.jpg")
        assertEquals(SaveResult.Ok(GoneResult.MarkedMissing("One.jpg")), gone.markGone(id))
        assertEquals(Presence.MISSING, presenceOf(id))
        assertEquals(Presence.PRESENT, presenceOf(other), "its file is not there either, but nobody asked")
        assertEquals(setOf(pictures, pictures.resolve("One.jpg")), tree.attributeCalls.toSet())
    }

    @Test
    fun `an image left out of the photos is taken out in the same way`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "icon.png")
        checkNotNull(catalog.rowById(id)).choice = Verdict.LEFT_OUT
        assertEquals(SaveResult.Ok(GoneResult.MarkedMissing("icon.png")), gone.markGone(id))
        assertEquals(Verdict.LEFT_OUT, catalog.rowById(id)?.choice, "her choice is kept for when it comes back")
    }

    @Test
    fun `a file now stored only online has gone`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "One.jpg")
        tree.onlineOnly(tree.file(pictures.resolve("One.jpg")))
        assertEquals(SaveResult.Ok(GoneResult.MarkedMissing("One.jpg")), gone.markGone(id))
    }

    @Test
    fun `a file with a link in its place has gone, as a check of the folders would say`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "One.jpg")
        tree.link(pictures.resolve("One.jpg"))
        assertEquals(SaveResult.Ok(GoneResult.MarkedMissing("One.jpg")), gone.markGone(id))
    }

    @Test
    fun `an image whose own folder was deleted inside a chosen folder that is there has gone`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(wedding, "One.jpg")
        assertEquals(SaveResult.Ok(GoneResult.MarkedMissing("One.jpg")), gone.markGone(id))
    }

    @Test
    fun `an image whose file is there after all is left alone`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "One.jpg")
        tree.file(pictures.resolve("One.jpg"))
        assertLeftAlone(GoneResult.StillThere, id)
    }

    @Test
    fun `an image whose file may not be looked at, or can't be for any other reason, is left alone`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "One.jpg")
        for (problem in listOf(FileResult.NotAllowed, FileResult.Failed("the drive is not ready"), FileResult.Refused)) {
            tree.attributesProblem[pictures.resolve("One.jpg")] = problem
            assertLeftAlone(GoneResult.StillThere, id)
        }
    }

    @Test
    fun `an image is left alone while its chosen folder is not there`() = runTest {
        track(1, pictures)
        assertLeftAlone(GoneResult.FolderUnreachable, image(pictures, "One.jpg"))
    }

    @Test
    fun `an image is left alone while another drive is where its folder's drive was`() = runTest {
        track(1, tree.dir(pictures))
        drives.answer = { DriveDetails(DriveIdentity("another"), "Label") }
        assertLeftAlone(GoneResult.FolderUnreachable, image(pictures, "One.jpg"))
    }

    @Test
    fun `an image is left alone when its drive goes just before its file is looked for`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "One.jpg")
        tree.file(pictures.resolve("One.jpg"))
        tree.onAttributes = { path ->
            if (path == pictures.resolve("One.jpg")) {
                tree.remove(pictures)
                tree.remove(path)
            }
        }
        assertLeftAlone(GoneResult.FolderUnreachable, id)
    }

    @Test
    fun `an image is left alone when another drive takes the place of its own while its file is looked for`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "One.jpg")
        tree.onAttributes = { path -> if (path != pictures) drives.answer = { DriveDetails(DriveIdentity("another"), "Label") } }
        assertLeftAlone(GoneResult.FolderUnreachable, id)
    }

    @Test
    fun `an image in a chosen folder inside another is left alone when either can't be reached`() = runTest {
        track(1, tree.dir(pictures))
        track(2, wedding, reachedByOuter = true)
        val id = image(wedding, "One.jpg")
        assertLeftAlone(GoneResult.FolderUnreachable, id)
        tree.dir(wedding)
        tree.remove(pictures)
        assertLeftAlone(GoneResult.FolderUnreachable, id)
        tree.dir(pictures)
        assertEquals(SaveResult.Ok(GoneResult.MarkedMissing("One.jpg")), gone.markGone(id))
    }

    @Test
    fun `a chosen folder somewhere else, or with a name that only starts the same, does not matter`() = runTest {
        track(1, tree.dir(pictures))
        track(2, pictures.resolveSibling("Pic"))
        track(3, wedding)
        val id = image(pictures, "One.jpg")
        assertEquals(SaveResult.Ok(GoneResult.MarkedMissing("One.jpg")), gone.markGone(id))
    }

    @Test
    fun `an image that is missing or forgotten already is not told as gone again`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "One.jpg")
        checkNotNull(catalog.rowById(id)).presence = Presence.MISSING
        assertEquals(SaveResult.Ok(GoneResult.AlreadyGone), gone.markGone(id))
        assertEquals(SaveResult.Ok(GoneResult.AlreadyGone), gone.markGone(PhotoId(99)))
    }

    @Test
    fun `an image that something else takes out while its file is looked for is not told as gone again`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "One.jpg")
        tree.onAttributes = { checkNotNull(catalog.rowById(id)).presence = Presence.MISSING }
        assertEquals(SaveResult.Ok(GoneResult.AlreadyGone), gone.markGone(id))
    }

    @Test
    fun `an image under no chosen folder any more is left alone`() = runTest {
        assertLeftAlone(GoneResult.FolderUnreachable, image(pictures, "One.jpg"))
    }

    @Test
    fun `a full disk changes nothing, and an unexpected failure is passed on`() = runTest {
        track(1, tree.dir(pictures))
        val id = image(pictures, "One.jpg")
        catalog.diskFullOnMissing = true
        assertEquals(SaveResult.DiskFull, gone.markGone(id))
        assertEquals(Presence.PRESENT, presenceOf(id))
        tree.onAttributes = { error("a bug") }
        assertFailsWith<IllegalStateException> { gone.markGone(id) }
    }
}
