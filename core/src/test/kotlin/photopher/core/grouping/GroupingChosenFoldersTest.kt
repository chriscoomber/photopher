package photopher.core.grouping

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class GroupingChosenFoldersTest {
    private val grouping = Grouping(Locale.ENGLISH)
    private val pictures = testPath("lib", "Pictures")

    private fun TestLibrary.rows(): List<ChosenFolder> = grouping.chosenFolders(snapshot())

    /** Each row as its name, its count and the folder it is inside of. */
    private fun TestLibrary.shown(): List<Triple<String, Int, String?>> = rows().map { Triple(it.folder.name, it.photoCount, it.insideOf) }

    /** Pictures (tracked) with a photo of its own and one in Holidays inside it. */
    private fun library() = TestLibrary().apply {
        tracked(1, pictures, "Pictures")
        folder(10, pictures)
        folder(11, testPath("lib", "Pictures", "Holidays"))
        photo(100, 10, "a.jpg")
        photo(101, 11, "b.jpg")
    }

    @Test
    fun `every chosen folder is listed A to Z by its name in Photopher, numbers by value`() {
        val lib = TestLibrary()
        lib.tracked(1, testPath("a"), "Trip 10")
        lib.tracked(2, testPath("b"), "trip 2")
        lib.tracked(3, testPath("c"), "Álbum")
        lib.tracked(4, testPath("d"), "Zoo")
        assertEquals(listOf("Álbum", "trip 2", "Trip 10", "Zoo"), lib.rows().map { it.folder.name })
    }

    @Test
    fun `names that compare equal are in a fixed order`() {
        val lib = TestLibrary()
        lib.tracked(1, testPath("a"), "Cafe")
        lib.tracked(2, testPath("b"), "Café")
        val swapped = TestLibrary()
        swapped.tracked(2, testPath("b"), "Café")
        swapped.tracked(1, testPath("a"), "Cafe")
        assertEquals(lib.rows().map { it.folder.name }, swapped.rows().map { it.folder.name })
    }

    @Test
    fun `the count is of the photos in the folder and its sub-folders, as on its tile`() {
        val lib = library()
        assertEquals(listOf(Triple("Pictures", 2, null)), lib.shown())
        assertEquals(2, grouping.topLevel(lib.snapshot(), ShowBy.FOLDER).tiles.single().photoCount)
    }

    @Test
    fun `a folder with no photos counts none, whether or not anything was found in it`() {
        val lib = TestLibrary()
        lib.tracked(1, testPath("Empty"), "Empty")
        // Only left-out images: its row is there, and no photo is in it.
        lib.tracked(2, testPath("Downloads"), "Downloads")
        lib.folder(20, testPath("Downloads"))
        assertEquals(listOf(Triple("Downloads", 0, null), Triple("Empty", 0, null)), lib.shown())
    }

    @Test
    fun `a folder inside another has its own count and says what it is inside of, and the outer one counts its photos too`() {
        val lib = library()
        lib.tracked(2, testPath("lib", "Pictures", "Holidays"), "Summer", reachedByOuter = true)
        assertEquals(listOf(Triple("Pictures", 2, null), Triple("Summer", 1, "Pictures")), lib.shown())
    }

    @Test
    fun `a folder inside a hidden folder of another has only its count, which the outer one leaves out`() {
        val lib = library()
        val wedding = testPath("lib", "Pictures", "Private", "Wedding")
        lib.tracked(2, wedding, "Wedding", reachedByOuter = false)
        // Rows link the two, as after the folder between them was made hidden.
        lib.folder(12, testPath("lib", "Pictures", "Private"))
        lib.folder(13, wedding)
        lib.photo(102, 13, "c.jpg")
        assertEquals(listOf(Triple("Pictures", 2, null), Triple("Wedding", 1, null)), lib.shown())
        val tiles = grouping.topLevel(lib.snapshot(), ShowBy.FOLDER).tiles
        assertEquals(listOf(2, 1), tiles.map { it.photoCount })
    }

    @Test
    fun `three folders inside one another each name the nearest one around them`() {
        val lib = library()
        lib.tracked(2, testPath("lib", "Pictures", "Holidays"), "Holidays", reachedByOuter = true)
        lib.tracked(3, testPath("lib", "Pictures", "Holidays", "2019"), "Beach", reachedByOuter = true)
        assertEquals(listOf(Triple("Beach", 0, "Holidays"), Triple("Holidays", 1, "Pictures"), Triple("Pictures", 2, null)), lib.shown())
    }

    @Test
    fun `the same place on another drive is around nothing here`() {
        val lib = library()
        lib.tracked(2, testPath("lib", "Pictures", "Holidays"), "Other", testDriveB, reachedByOuter = true)
        assertEquals(listOf(Triple("Other", 0, null), Triple("Pictures", 2, null)), lib.shown())
    }

    @Test
    fun `no chosen folder gives no rows`() {
        assertEquals(emptyList(), TestLibrary().rows())
    }
}
