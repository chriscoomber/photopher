package photopher.core.grouping

import photopher.core.library.FolderNode
import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.library.TrackedFolder
import photopher.core.photo.PhotoId
import photopher.core.place.DriveIdentity
import photopher.core.place.FolderId
import photopher.core.place.TrackedFolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import java.io.File
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GroupingFolderTopLevelTest {
    private val sep = File.separator
    private val driveA = DriveIdentity("drive-a")
    private val driveB = DriveIdentity("drive-b")
    private val grouping = Grouping(Grouping.nameOrderFor(Locale.ENGLISH))

    /** A path under a made-up top folder, written with the platform's separator. */
    private fun path(vararg parts: String) = sep + parts.joinToString(sep)

    /** Collects the rows of a snapshot, then builds it. */
    private inner class Library {
        private val photos = linkedMapOf<PhotoId, PhotoSummary>()
        private val folders = linkedMapOf<FolderId, FolderNode>()
        private val tracked = mutableListOf<TrackedFolder>()

        fun tracked(id: Long, path: String, name: String, drive: DriveIdentity = driveA, reachedByOuter: Boolean = false) {
            tracked += TrackedFolder(TrackedFolderId(id), drive, path, UpperCaseUtf16PathKeys.keyOf(path), name, reachedByOuter)
        }

        fun folder(id: Long, path: String, drive: DriveIdentity = driveA) {
            folders[FolderId(id)] = FolderNode(FolderId(id), drive, path, UpperCaseUtf16PathKeys.keyOf(path), null)
        }

        fun photo(id: Long, folder: Long, name: String, takenAt: LocalDateTime? = null) {
            photos[PhotoId(id)] = PhotoSummary(PhotoId(id), FolderId(folder), UpperCaseUtf16PathKeys.keyOf(name), takenAt)
        }

        fun top(): GroupLevel = grouping.folderTopLevel(LibrarySnapshot(1, photos, folders, tracked.toList()))
    }

    private fun at(day: Int, hour: Int = 12, second: Int = 0) = LocalDateTime.of(2021, 5, day, hour, 0, second)

    @Test
    fun `one tile per tracked folder that holds photos`() {
        val lib = Library()
        lib.tracked(1, path("lib", "Pictures"), "Pictures")
        lib.tracked(2, path("lib", "Desktop"), "Desktop")
        lib.folder(10, path("lib", "Pictures"))
        lib.folder(11, path("lib", "Desktop"))
        lib.photo(100, 10, "a.jpg")
        lib.photo(101, 11, "b.jpg")
        val level = lib.top()
        assertEquals(listOf("Desktop", "Pictures"), level.tiles.map { it.name })
        assertTrue(level.photos.isEmpty())
    }

    @Test
    fun `a tracked folder with no photos has no tile`() {
        val lib = Library()
        lib.tracked(1, path("lib", "Pictures"), "Pictures")
        lib.tracked(2, path("lib", "Empty"), "Empty")
        lib.folder(10, path("lib", "Pictures"))
        lib.folder(11, path("lib", "Empty"))
        lib.photo(100, 10, "a.jpg")
        assertEquals(listOf("Pictures"), lib.top().tiles.map { it.name })
    }

    @Test
    fun `the count includes photos in sub-folders`() {
        val lib = Library()
        lib.tracked(1, path("lib", "Pictures"), "Pictures")
        lib.folder(10, path("lib", "Pictures"))
        lib.folder(11, path("lib", "Pictures", "2020"))
        lib.folder(12, path("lib", "Pictures", "2020", "trip"))
        lib.photo(100, 10, "a.jpg")
        lib.photo(101, 11, "b.jpg")
        lib.photo(102, 12, "c.jpg")
        assertEquals(3, lib.top().tiles.single().photoCount)
    }

    @Test
    fun `a tracked folder inside another and reached by its walk has no tile of its own and its photos count in the outer tile`() {
        val lib = Library()
        lib.tracked(1, path("lib", "Pictures"), "Pictures")
        lib.tracked(2, path("lib", "Pictures", "Trip"), "Trip", reachedByOuter = true)
        lib.folder(10, path("lib", "Pictures"))
        lib.folder(11, path("lib", "Pictures", "Trip"))
        lib.photo(100, 10, "a.jpg")
        lib.photo(101, 11, "b.jpg")
        val tiles = lib.top().tiles
        assertEquals(listOf("Pictures"), tiles.map { it.name })
        assertEquals(2, tiles.single().photoCount)
    }

    @Test
    fun `a tracked folder inside a hidden folder of another is its own tile and its photos are not in the outer tile`() {
        val lib = Library()
        lib.tracked(1, path("lib", "Pictures"), "Pictures")
        lib.tracked(2, path("lib", "Pictures", ".secret", "Trip"), "Trip", reachedByOuter = false)
        lib.folder(10, path("lib", "Pictures"))
        lib.folder(11, path("lib", "Pictures", ".secret", "Trip"))
        lib.photo(100, 10, "a.jpg")
        lib.photo(101, 11, "b.jpg")
        val tiles = lib.top().tiles
        assertEquals(listOf("Pictures", "Trip"), tiles.map { it.name })
        assertEquals(listOf(1, 1), tiles.map { it.photoCount })
    }

    @Test
    fun `a tracked folder flagged as reached but with no folder around it is a tile of its own`() {
        val lib = Library()
        lib.tracked(2, path("lib", "Pictures", "Trip"), "Trip", reachedByOuter = true)
        lib.folder(11, path("lib", "Pictures", "Trip"))
        lib.photo(101, 11, "b.jpg")
        assertEquals(listOf("Trip"), lib.top().tiles.map { it.name })
    }

    @Test
    fun `the same place on two drives gives two tiles`() {
        val lib = Library()
        lib.tracked(1, path("lib", "Pictures"), "Pictures", driveA)
        lib.tracked(2, path("lib", "Pictures"), "Pictures backup", driveB)
        lib.folder(10, path("lib", "Pictures"), driveA)
        lib.folder(11, path("lib", "Pictures"), driveB)
        lib.photo(100, 10, "a.jpg")
        lib.photo(101, 11, "b.jpg")
        lib.photo(102, 11, "c.jpg")
        val tiles = lib.top().tiles
        assertEquals(listOf("Pictures", "Pictures backup"), tiles.map { it.name })
        assertEquals(listOf(1, 2), tiles.map { it.photoCount })
    }

    @Test
    fun `a folder covered by no tracked folder is ignored`() {
        val lib = Library()
        lib.tracked(1, path("lib", "Pictures"), "Pictures")
        lib.folder(10, path("lib", "Pictures"))
        lib.folder(11, path("lib", "Elsewhere"))
        lib.photo(100, 10, "a.jpg")
        lib.photo(101, 11, "stray.jpg")
        val tiles = lib.top().tiles
        assertEquals(1, tiles.size)
        assertEquals(1, tiles.single().photoCount)
    }

    @Test
    fun `tiles are in A to Z order of their names ignoring capitals`() {
        val lib = Library()
        listOf("cherry", "Banana", "apple", "Date").forEachIndexed { index, name ->
            lib.tracked(index + 1L, path("lib", name), name)
            lib.folder(10L + index, path("lib", name))
            lib.photo(100L + index, 10L + index, "a.jpg")
        }
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), lib.top().tiles.map { it.name })
    }

    @Test
    fun `accented names sort next to plain ones`() {
        val lib = Library()
        listOf("Zebra", "Éclair", "Apple", "Eagle").forEachIndexed { index, name ->
            lib.tracked(index + 1L, path("lib", name), name)
            lib.folder(10L + index, path("lib", name))
            lib.photo(100L + index, 10L + index, "a.jpg")
        }
        assertEquals(listOf("Apple", "Eagle", "Éclair", "Zebra"), lib.top().tiles.map { it.name })
    }

    @Test
    fun `equal names keep a fixed order by folder`() {
        val lib = Library()
        lib.tracked(7, path("lib", "x"), "Same")
        lib.tracked(3, path("lib", "y"), "same")
        lib.tracked(5, path("lib", "z"), "Same")
        listOf(7L to "x", 3L to "y", 5L to "z").forEach { (id, name) ->
            lib.folder(id, path("lib", name))
            lib.photo(100 + id, id, "a.jpg")
        }
        // Ties go to the name key, then to the tracked folder's ID; the name key is the same here.
        assertEquals(listOf("same", "Same", "Same"), lib.top().tiles.map { it.name })
        assertEquals(listOf(3L, 5L, 7L), lib.top().tiles.map { it.trackedFolder.value })
    }

    private fun libraryWithOneTile(): Library = Library().also {
        it.tracked(1, path("lib", "T"), "T")
        it.folder(10, path("lib", "T"))
    }

    @Test
    fun `the collage holds the four newest photos by date taken`() {
        val lib = libraryWithOneTile()
        (1..6).forEach { lib.photo(100L + it, 10, "p$it.jpg", at(day = it)) }
        val tile = lib.top().tiles.single()
        assertEquals(6, tile.photoCount)
        assertEquals(listOf(106L, 105L, 104L, 103L), tile.collage.map { it.value })
    }

    @Test
    fun `undated photos come after dated ones in the collage`() {
        val lib = libraryWithOneTile()
        lib.photo(101, 10, "a.jpg", null)
        lib.photo(102, 10, "b.jpg", at(1))
        lib.photo(103, 10, "c.jpg", null)
        lib.photo(104, 10, "d.jpg", at(2))
        assertEquals(listOf(104L, 102L, 101L, 103L), lib.top().tiles.single().collage.map { it.value })
    }

    @Test
    fun `photos taken at the same moment are ordered by full path from A to Z`() {
        val lib = libraryWithOneTile()
        lib.folder(11, path("lib", "T", "sub"))
        lib.photo(101, 10, "z.jpg", at(1))
        lib.photo(102, 11, "a.jpg", at(1)) // ...\T\SUB\A.JPG comes before ...\T\Z.JPG
        lib.photo(103, 10, "b.jpg", at(1))
        assertEquals(listOf(103L, 102L, 101L), lib.top().tiles.single().collage.map { it.value })
    }

    @Test
    fun `photos taken a second apart are ordered by date before path`() {
        val lib = libraryWithOneTile()
        lib.photo(101, 10, "a.jpg", at(1, second = 0))
        lib.photo(102, 10, "z.jpg", at(1, second = 1))
        assertEquals(listOf(102L, 101L), lib.top().tiles.single().collage.map { it.value })
    }

    @Test
    fun `undated photos are ordered among themselves by full path from A to Z`() {
        val lib = libraryWithOneTile()
        lib.photo(101, 10, "c.jpg", null)
        lib.photo(102, 10, "a.jpg", null)
        lib.photo(103, 10, "b.jpg", null)
        assertEquals(listOf(102L, 103L, 101L), lib.top().tiles.single().collage.map { it.value })
    }

    @Test
    fun `full paths compare ignoring capitals`() {
        val lib = libraryWithOneTile()
        // As typed, "C" sorts before "b"; as path keys (capitals folded) "B" comes before "C".
        lib.folder(11, path("lib", "T", "C"))
        lib.folder(12, path("lib", "T", "b"))
        lib.photo(101, 11, "x.jpg", at(1))
        lib.photo(102, 12, "x.jpg", at(1))
        assertEquals(listOf(102L, 101L), lib.top().tiles.single().collage.map { it.value })
    }

    @Test
    fun `the path order compares letters plainly without language rules`() {
        val lib = libraryWithOneTile()
        // A language-aware order would put the accented "A" next to "A", before "Z".
        lib.folder(11, path("lib", "T", "Ä"))
        lib.folder(12, path("lib", "T", "Z"))
        lib.photo(101, 11, "x.jpg", at(1))
        lib.photo(102, 12, "x.jpg", at(1))
        assertEquals(listOf(102L, 101L), lib.top().tiles.single().collage.map { it.value })
    }

    @Test
    fun `photos with the same date and path keep a fixed order by photo ID`() {
        val lib = libraryWithOneTile()
        lib.photo(109, 10, "same.jpg", at(1))
        lib.photo(104, 10, "same.jpg", at(1))
        lib.photo(107, 10, "same.jpg", at(1))
        assertEquals(listOf(104L, 107L, 109L), lib.top().tiles.single().collage.map { it.value })
    }

    @Test
    fun `a tile with fewer than four photos has a shorter collage`() {
        val lib = libraryWithOneTile()
        lib.photo(101, 10, "a.jpg", at(1))
        lib.photo(102, 10, "b.jpg", at(2))
        val tile = lib.top().tiles.single()
        assertEquals(2, tile.collage.size)
        assertEquals(2, tile.photoCount)
    }

    @Test
    fun `a tile carries its folder's name and place`() {
        val lib = Library()
        lib.tracked(4, path("lib", "My Pictures"), "Family photos")
        lib.folder(10, path("lib", "My Pictures"))
        lib.photo(101, 10, "a.jpg", at(1))
        val tile = lib.top().tiles.single()
        assertEquals("Family photos", tile.name)
        assertEquals(path("lib", "My Pictures"), tile.place)
        assertEquals(TrackedFolderId(4), tile.trackedFolder)
    }

    @Test
    fun `a snapshot with nothing in it gives no tiles`() {
        val level = grouping.folderTopLevel(LibrarySnapshot.EMPTY)
        assertTrue(level.tiles.isEmpty())
        assertTrue(level.photos.isEmpty())
    }
}
