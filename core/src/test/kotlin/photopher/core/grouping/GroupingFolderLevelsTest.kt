package photopher.core.grouping

import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GroupingFolderLevelsTest {
    private val grouping = Grouping(Locale.ENGLISH)

    private fun key(folder: Long) = GroupKey.Folder(FolderId(folder))

    private fun ids(vararg values: Long) = values.map { PhotoId(it) }

    /**
     * Pictures (tracked, named "My pictures") holds two photos of its own and:
     * Holidays (one photo, and 2019 with two photos), Christmas 2 (one photo), Christmas 10 (one photo),
     * Scans (nothing of its own) › Family (two photos), and Empty (no photos at any depth, with a sub-folder).
     */
    private fun pictures(): TestLibrary = TestLibrary().apply {
        tracked(1, testPath("Pictures"), "My pictures")
        folder(10, testPath("Pictures"))
        folder(11, testPath("Pictures", "Holidays"))
        folder(12, testPath("Pictures", "Holidays", "2019"))
        folder(13, testPath("Pictures", "Christmas 2"))
        folder(14, testPath("Pictures", "Christmas 10"))
        folder(15, testPath("Pictures", "Scans"))
        folder(16, testPath("Pictures", "Scans", "Family"))
        folder(17, testPath("Pictures", "Empty"))
        folder(18, testPath("Pictures", "Empty", "Deeper"))
        photo(100, 10, "a.jpg", takenOn(1))
        photo(101, 10, "b.jpg", takenOn(2))
        photo(110, 11, "h.jpg", takenOn(3))
        photo(120, 12, "x.jpg", takenOn(4))
        photo(121, 12, "y.jpg", takenOn(5))
        photo(130, 13, "c2.jpg")
        photo(140, 14, "c10.jpg")
        photo(160, 16, "f1.jpg", takenOn(6))
        photo(161, 16, "f2.jpg", takenOn(7))
    }

    private fun TestLibrary.level(folder: Long): GroupLevel? = grouping.level(snapshot(), key(folder))

    // ---- What a level shows ----

    @Test
    fun `inside a folder the sub-folder tiles come with the folder's own photos`() {
        val level = assertNotNull(pictures().level(10))
        assertEquals(listOf("Christmas 2", "Christmas 10", "Holidays", "Scans › Family"), level.tiles.map { it.name })
        assertEquals(ids(101, 100), level.photos)
    }

    @Test
    fun `sub-folder tiles are in A to Z order of their real names with numbers by value`() {
        val names = assertNotNull(pictures().level(10)).tiles.map { it.name }
        assertTrue(names.indexOf("Christmas 2") < names.indexOf("Christmas 10"))
    }

    @Test
    fun `each tile's count includes its sub-folders`() {
        val tiles = assertNotNull(pictures().level(10)).tiles.associateBy { it.name }
        assertEquals(3, tiles.getValue("Holidays").photoCount)
        assertEquals(2, tiles.getValue("Scans › Family").photoCount)
    }

    @Test
    fun `a tile's collage uses only the photos in that group, newest first`() {
        val tiles = assertNotNull(pictures().level(10)).tiles.associateBy { it.name }
        assertEquals(ids(121, 120, 110), tiles.getValue("Holidays").collage)
    }

    @Test
    fun `a tile carries the full place of the folder it opens`() {
        val tiles = assertNotNull(pictures().level(10)).tiles.associateBy { it.name }
        assertEquals(testPath("Pictures", "Holidays"), tiles.getValue("Holidays").place)
        assertEquals(key(11), tiles.getValue("Holidays").key)
    }

    @Test
    fun `a level carries its folder's full place`() {
        assertEquals(testPath("Pictures", "Holidays"), assertNotNull(pictures().level(11)).place)
    }

    @Test
    fun `a folder's own photos are newest first, then by full path, undated last by full path`() {
        val lib = TestLibrary().apply {
            tracked(1, testPath("T"), "T")
            folder(10, testPath("T"))
            photo(1, 10, "d.jpg", null)
            photo(2, 10, "b.jpg", takenOn(1))
            photo(3, 10, "a.jpg", takenOn(1))
            photo(4, 10, "c.jpg", null)
            photo(5, 10, "e.jpg", takenOn(9))
        }
        assertEquals(ids(5, 3, 2, 4, 1), assertNotNull(lib.level(10)).photos)
    }

    @Test
    fun `the photo sequence of a level is its own photos only, not its sub-folders'`() {
        val lib = pictures()
        assertEquals(ids(110), grouping.photoSequence(lib.snapshot(), key(11)))
        assertEquals(ids(101, 100), grouping.photoSequence(lib.snapshot(), key(10)))
    }

    @Test
    fun `the photo sequence of a place that is not a level is empty`() {
        assertEquals(emptyList(), grouping.photoSequence(pictures().snapshot(), key(999)))
    }

    @Test
    fun `a group with only sub-groups has no photos of its own`() {
        val lib = pictures().apply {
            folder(19, testPath("Pictures", "Holidays", "2020"))
            photo(190, 19, "z.jpg")
            removePhoto(110)
        }
        val level = assertNotNull(lib.level(11))
        assertEquals(listOf("2019", "2020"), level.tiles.map { it.name })
        assertEquals(emptyList(), level.photos)
    }

    // ---- A photo's folder by real names ----

    @Test
    fun `a folder's names run from the tracked folder's real name down, never its name in Photopher`() {
        assertEquals(listOf("Pictures", "Holidays", "2019"), grouping.folderNames(pictures().snapshot(), FolderId(12)))
        assertEquals(listOf("Pictures"), grouping.folderNames(pictures().snapshot(), FolderId(10)))
    }

    @Test
    fun `a folder inside a combined chain is named part by part`() {
        assertEquals(listOf("Pictures", "Scans", "Family"), grouping.folderNames(pictures().snapshot(), FolderId(16)))
    }

    @Test
    fun `a tracked folder reached by an outer one is named from the outer folder down`() {
        val lib = pictures().apply { tracked(2, testPath("Pictures", "Holidays"), "Trips", reachedByOuter = true) }
        assertEquals(listOf("Pictures", "Holidays", "2019"), grouping.folderNames(lib.snapshot(), FolderId(12)))
    }

    @Test
    fun `a folder under no top-level group has no names`() {
        assertNull(grouping.folderNames(pictures().snapshot(), FolderId(999)))
    }

    // ---- A folder's heading in the list of left-out images ----

    @Test
    fun `a folder's heading starts with the friendly name, then the real names below it`() {
        assertEquals(listOf("My pictures", "Holidays", "2019"), grouping.folderHeading(pictures().snapshot(), FolderId(12)))
        assertEquals(listOf("My pictures"), grouping.folderHeading(pictures().snapshot(), FolderId(10)))
    }

    @Test
    fun `a folder with no photos at any depth still has a heading`() {
        assertEquals(listOf("My pictures", "Empty", "Deeper"), grouping.folderHeading(pictures().snapshot(), FolderId(18)))
    }

    @Test
    fun `a folder inside a hidden folder of another tracked folder has a heading starting with its own name`() {
        val lib = pictures().apply {
            folder(60, testPath("Pictures", "Private", "Wedding"))
            folder(61, testPath("Pictures", "Private", "Wedding", "Sent"))
            tracked(2, testPath("Pictures", "Private", "Wedding"), "Our wedding", reachedByOuter = false)
        }
        assertEquals(listOf("Our wedding", "Sent"), grouping.folderHeading(lib.snapshot(), FolderId(61)))
    }

    @Test
    fun `a tracked folder reached by an outer one has a heading starting with the outer folder's name`() {
        val lib = pictures().apply { tracked(2, testPath("Pictures", "Holidays"), "Trips", reachedByOuter = true) }
        assertEquals(listOf("My pictures", "Holidays"), grouping.folderHeading(lib.snapshot(), FolderId(11)))
    }

    @Test
    fun `a folder under no top-level group has no heading`() {
        assertNull(grouping.folderHeading(pictures().snapshot(), FolderId(999)))
    }

    // ---- The hide rule ----

    @Test
    fun `a folder with no photos at any depth is never a tile`() {
        val names = assertNotNull(pictures().level(10)).tiles.map { it.name }
        assertTrue(names.none { it.startsWith("Empty") }, "$names")
    }

    @Test
    fun `a folder with no photos at any depth is not a level`() {
        assertNull(pictures().level(17))
        assertNull(pictures().level(18))
    }

    @Test
    fun `a folder that is gone is not a level`() {
        assertNull(pictures().level(999))
    }

    @Test
    fun `a folder under no top-level tile is not a level`() {
        val lib = pictures().apply {
            folder(50, testPath("Elsewhere"))
            photo(500, 50, "stray.jpg")
        }
        assertNull(lib.level(50))
    }

    // ---- Chains ----

    @Test
    fun `a folder with no photos of its own and one sub-group is combined with it and opens its last folder`() {
        val tile = assertNotNull(pictures().level(10)).tiles.single { it.name == "Scans › Family" }
        assertEquals(key(16), tile.key)
        assertEquals(testPath("Pictures", "Scans", "Family"), tile.place)
    }

    @Test
    fun `a folder inside a chain is not a level`() {
        assertNull(pictures().level(15))
    }

    @Test
    fun `the path shows a chain as one part`() {
        val level = assertNotNull(pictures().level(16))
        assertEquals(listOf("My pictures", "Scans › Family"), level.path.map { it.name })
        assertEquals(listOf(key(10), key(16)), level.path.map { it.key })
    }

    @Test
    fun `a chain at the top level is one tile named with the friendly name first`() {
        val lib = TestLibrary().apply {
            tracked(1, testPath("Phone"), "Phone backup")
            folder(10, testPath("Phone"))
            folder(11, testPath("Phone", "DCIM"))
            folder(12, testPath("Phone", "DCIM", "Camera"))
            photo(100, 12, "a.jpg")
        }
        val tile = grouping.topLevel(lib.snapshot(), ShowBy.FOLDER).tiles.single()
        assertEquals("Phone backup › DCIM › Camera", tile.name)
        assertEquals(key(12), tile.key)
        assertEquals(testPath("Phone", "DCIM", "Camera"), tile.place)
        val level = assertNotNull(lib.level(12))
        assertEquals(listOf("Phone backup › DCIM › Camera"), level.path.map { it.name })
        assertNull(lib.level(10), "the chain's first folder is not a level of its own")
    }

    @Test
    fun `a chain at the top level takes its place in the A to Z order by its full name`() {
        val lib = TestLibrary().apply {
            tracked(1, testPath("Phone"), "Phone backup")
            folder(10, testPath("Phone"))
            folder(11, testPath("Phone", "DCIM"))
            photo(100, 11, "a.jpg")
            tracked(2, testPath("Pics"), "Phone")
            folder(20, testPath("Pics"))
            photo(200, 20, "b.jpg")
            tracked(3, testPath("Zed"), "Photos")
            folder(30, testPath("Zed"))
            photo(300, 30, "c.jpg")
        }
        assertEquals(listOf("Phone", "Phone backup › DCIM", "Photos"), grouping.topLevel(lib.snapshot(), ShowBy.FOLDER).tiles.map { it.name })
    }

    @Test
    fun `a chain splits when photos appear directly in its first folder`() {
        val lib = pictures()
        lib.photo(150, 15, "scan.jpg")
        val inPictures = assertNotNull(lib.level(10))
        assertTrue("Scans" in inPictures.tiles.map { it.name })
        val inScans = assertNotNull(lib.level(15))
        assertEquals(listOf("Family"), inScans.tiles.map { it.name })
        assertEquals(listOf("My pictures", "Scans", "Family"), assertNotNull(lib.level(16)).path.map { it.name })
    }

    @Test
    fun `chains are combined at every depth`() {
        val lib = pictures().apply {
            folder(20, testPath("Pictures", "Holidays", "2019", "Spain"))
            folder(21, testPath("Pictures", "Holidays", "2019", "Spain", "Day 1"))
            photo(210, 21, "d.jpg")
            removePhoto(120)
            removePhoto(121)
        }
        val inHolidays = assertNotNull(lib.level(11))
        assertEquals(listOf("2019 › Spain › Day 1"), inHolidays.tiles.map { it.name })
        assertEquals(listOf("My pictures", "Holidays", "2019 › Spain › Day 1"), assertNotNull(lib.level(21)).path.map { it.name })
    }

    // ---- Names ----

    @Test
    fun `the friendly name is used only at the top level and in the first path part`() {
        val lib = pictures()
        assertEquals("My pictures", grouping.topLevel(lib.snapshot(), ShowBy.FOLDER).tiles.single().name)
        assertEquals(listOf("My pictures", "Holidays", "2019"), assertNotNull(lib.level(12)).path.map { it.name })
    }

    @Test
    fun `a tracked folder inside another and reached by its walk shows inside it under its real name`() {
        val lib = pictures().apply { tracked(2, testPath("Pictures", "Holidays"), "Trips", reachedByOuter = true) }
        assertEquals(listOf("My pictures"), grouping.topLevel(lib.snapshot(), ShowBy.FOLDER).tiles.map { it.name })
        assertTrue("Holidays" in assertNotNull(lib.level(10)).tiles.map { it.name })
        assertEquals(listOf("My pictures", "Holidays"), assertNotNull(lib.level(11)).path.map { it.name })
    }

    @Test
    fun `a tracked folder inside a hidden folder of another is reached only from its own tile`() {
        val lib = pictures().apply {
            tracked(2, testPath("Pictures", ".private", "Wedding"), "Wedding", reachedByOuter = false)
            folder(30, testPath("Pictures", ".private", "Wedding"))
            folder(31, testPath("Pictures", ".private", "Wedding", "Party"))
            photo(300, 30, "w.jpg")
            photo(310, 31, "p.jpg")
        }
        assertEquals(listOf("My pictures", "Wedding"), grouping.topLevel(lib.snapshot(), ShowBy.FOLDER).tiles.map { it.name })
        assertTrue(assertNotNull(lib.level(10)).tiles.none { it.name.contains("Wedding") })
        assertEquals(listOf("Wedding", "Party"), assertNotNull(lib.level(31)).path.map { it.name })
    }

    @Test
    fun `equal names are ordered by exact name then by full path`() {
        val lib = TestLibrary().apply {
            tracked(1, testPath("T"), "T")
            folder(10, testPath("T"))
            photo(100, 10, "own.jpg")
            folder(11, testPath("T", "trip"))
            folder(12, testPath("T", "Trip"))
            photo(110, 11, "a.jpg")
            photo(120, 12, "b.jpg")
        }
        assertEquals(listOf("Trip", "trip"), assertNotNull(lib.level(10)).tiles.map { it.name })
    }

    // ---- The top level ----

    @Test
    fun `the top level has an empty path and no place`() {
        val top = grouping.topLevel(pictures().snapshot(), ShowBy.FOLDER)
        assertEquals(emptyList(), top.path)
        assertNull(top.place)
        assertEquals(emptyList(), top.photos)
    }

    @Test
    fun `opening a top-level tile gives a path of its friendly name`() {
        val level = assertNotNull(pictures().level(10))
        assertEquals(listOf(PathPart("My pictures", key(10))), level.path)
    }

    // ---- The nearest level that still exists ----

    @Test
    fun `the nearest existing level of a place that still exists is that place`() {
        val lib = pictures()
        assertEquals(key(12), grouping.nearestExisting(lib.snapshot(), listOf(key(10), key(11), key(12))))
    }

    @Test
    fun `the nearest existing level of a gone folder is the deepest level above it`() {
        val lib = pictures()
        val place = listOf(key(10), key(11), key(12))
        lib.removeFolder(12)
        assertEquals(key(11), grouping.nearestExisting(lib.snapshot(), place))
    }

    @Test
    fun `the nearest existing level is the top when nothing of the place is left`() {
        val lib = pictures()
        val place = listOf(key(10), key(11))
        for (folder in 10L..18L) lib.removeFolder(folder)
        assertNull(grouping.nearestExisting(lib.snapshot(), place))
    }

    @Test
    fun `a folder that became part of a chain gives way to the level above it`() {
        val lib = pictures()
        lib.photo(150, 15, "scan.jpg")
        val place = listOf(key(10), key(15))
        assertEquals(key(15), grouping.nearestExisting(lib.snapshot(), place))
        lib.removePhoto(150)
        assertEquals(key(10), grouping.nearestExisting(lib.snapshot(), place))
    }

    @Test
    fun `the level or its nearest gives the deepest level of the place that exists, with its path`() {
        val lib = pictures()
        val place = listOf(key(10), key(11), key(12))
        lib.removeFolder(12)
        val level = grouping.levelOrNearest(lib.snapshot(), ShowBy.FOLDER, place)
        assertEquals(listOf(key(10), key(11)), level.path.map { it.key })
    }

    @Test
    fun `the level or its nearest of an empty place is the top level`() {
        val level = grouping.levelOrNearest(pictures().snapshot(), ShowBy.FOLDER, emptyList())
        assertEquals(emptyList(), level.path)
        assertEquals(listOf("My pictures"), level.tiles.map { it.name })
    }

    // ---- Working out ----

    @Test
    fun `a new snapshot is worked out afresh even with the same version`() {
        val lib = pictures()
        val first = lib.snapshot()
        assertEquals(3, grouping.level(first, key(10))!!.tiles.single { it.name == "Holidays" }.photoCount)
        lib.photo(111, 11, "more.jpg")
        val second = lib.snapshot().copy(version = first.version)
        assertEquals(4, grouping.level(second, key(10))!!.tiles.single { it.name == "Holidays" }.photoCount)
    }
}
