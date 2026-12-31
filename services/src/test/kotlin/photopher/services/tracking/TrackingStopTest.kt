package photopher.services.tracking

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import photopher.core.album.Album
import photopher.core.album.AlbumId
import photopher.core.library.FolderNode
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.PathKey
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import photopher.core.ports.SaveResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrackingStopTest {
    private val drive = DriveIdentity("drive-1")
    private val pictures = TrackedFolderId(1)
    private val holidays = TrackedFolderId(2)

    /** `Pictures` with `Pictures\Holidays` chosen too, both allowed. */
    private fun TestScope.rig() = TrackingRig(this).also { rig ->
        val folders = listOf(tracked(rig, 1, "Pictures"), tracked(rig, 2, "Pictures\\Holidays", reached = true))
        rig.catalog.seedTracked(*folders.toTypedArray())
        rig.allowed.replaceAll(folders.map { rig.base.fileSystem.getPath(it.path) })
    }

    private fun tracked(rig: TrackingRig, id: Long, place: String, reached: Boolean = false): TrackedFolder {
        val path = rig.base.resolve(place).toString()
        return TrackedFolder(TrackedFolderId(id), drive, path, UpperCaseUtf16PathKeys.keyOf(path), place.substringAfterLast('\\'), reached)
    }

    /** Photos 1 to 3 in `Pictures`, 4 and 5 in `Holidays`, with [albums]. */
    private suspend fun library(rig: TrackingRig, vararg albums: Pair<Long, Set<Long>>): LibrarySnapshot {
        fun node(id: Long, place: String) = rig.base.resolve(place).toString().let { FolderNode(FolderId(id), drive, it, UpperCaseUtf16PathKeys.keyOf(it), null) }
        val photos = (1L..5L).map { PhotoSummary(PhotoId(it), FolderId(if (it <= 3) 10 else 11), "$it", PathKey("$it"), null, Camera.NOT_RECORDED) }
        return LibrarySnapshot(
            1, photos.associateBy { it.id }, listOf(node(10, "Pictures"), node(11, "Pictures\\Holidays")).associateBy { it.id }, rig.catalog.trackedFolders(),
            albums = albums.associate { (id, held) -> AlbumId(id) to Album(AlbumId(id), "Album $id", held.map(::PhotoId).toSet()) },
        )
    }

    @Test
    fun `the impact counts each photo that would go once, and names only the albums that lose one`() = runTest {
        val rig = rig()
        val impact = assertNotNull(rig.tracking.stopImpact(library(rig, 1L to setOf(1, 2, 4), 2L to setOf(2), 3L to setOf(4, 5), 4L to emptySet()), pictures))
        assertEquals(2, impact.photosInAlbums)
        assertEquals(setOf(AlbumId(1), AlbumId(2)), impact.albums)
        assertEquals(listOf(holidays), impact.staying.map { it.id })
        assertNull(impact.stillInside)
        assertEquals("Pictures", impact.folder.name)
    }

    @Test
    fun `a photo that is not in the library, as it is missing, is not counted, and an album with only such photos is not named`() = runTest {
        val rig = rig()
        val impact = assertNotNull(rig.tracking.stopImpact(library(rig, 1L to setOf(1, 90), 2L to setOf(91)), pictures))
        assertEquals(1, impact.photosInAlbums)
        assertEquals(setOf(AlbumId(1)), impact.albums)
    }

    @Test
    fun `whether choices are lost is asked only about what would go`() = runTest {
        val rig = rig()
        for (made in listOf(true, false)) {
            rig.catalog.choicesMade = made
            assertEquals(made, assertNotNull(rig.tracking.stopImpact(library(rig), pictures)).forgetsChoices)
        }
        val (outer, inner) = rig.catalog.trackedFolders().map { it.path }
        assertEquals(outer to listOf(inner), rig.catalog.choiceQuestions.first())
    }

    @Test
    fun `stopping a folder whose photos are shown inside another loses nothing`() = runTest {
        val rig = rig()
        rig.catalog.choicesMade = true
        val impact = assertNotNull(rig.tracking.stopImpact(library(rig, 1L to setOf(4)), holidays))
        assertEquals(pictures, impact.stillInside?.id)
        assertEquals(0, impact.photosInAlbums)
        assertFalse(impact.forgetsChoices)
        assertEquals(emptySet<Any>(), impact.albums + impact.staying)
    }

    @Test
    fun `there is no impact for a folder that is not tracked`() = runTest {
        val rig = rig()
        assertNull(rig.tracking.stopImpact(library(rig), TrackedFolderId(9)))
    }

    @Test
    fun `its place can be read until it is forgotten, and not after, except what is inside another folder`() = runTest {
        val rig = rig()
        val place = rig.base.resolve("Pictures")
        var allowedBeforeCommit = false
        rig.catalog.onForget = { allowedBeforeCommit = rig.allowed.allows(place) }
        assertEquals(SaveResult.Ok(true), rig.tracking.stop(pictures))
        assertTrue(allowedBeforeCommit)
        assertEquals(listOf(pictures), rig.catalog.forgotten)
        assertFalse(rig.allowed.allows(place) || rig.allowed.allows(place.resolve("a.jpg")))
        assertTrue(rig.allowed.allows(place.resolve("Holidays").resolve("b.jpg")))
    }

    @Test
    fun `neither the impact nor the stopping looks at a file or folder, or starts a look`() = runTest {
        val rig = rig()
        rig.tracking.stopImpact(library(rig), pictures)
        rig.tracking.stop(pictures)
        assertEquals(emptyList(), rig.tree.reads + rig.tree.lists + rig.tree.attributeCalls)
        assertEquals(emptyList(), rig.jobs.sent)
    }

    @Test
    fun `with a full disk, or for a folder that is not tracked, everything stays allowed`() = runTest {
        val rig = rig()
        assertEquals(SaveResult.Ok(false), rig.tracking.stop(TrackedFolderId(9)))
        rig.catalog.diskFullOnTrackedFolders = true
        assertEquals(SaveResult.DiskFull, rig.tracking.stop(pictures))
        assertTrue(rig.allowed.allows(rig.base.resolve("Pictures")))
    }
}
