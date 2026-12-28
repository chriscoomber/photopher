package photopher.core.grouping

import photopher.core.photo.PhotoId
import java.time.LocalDateTime
import java.time.Month
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GroupingDateLevelsTest {
    private val grouping = Grouping(Locale.ENGLISH)
    private val top = GroupKey.Top(ShowBy.DATE_TAKEN)

    private fun ids(vararg values: Long) = values.map { PhotoId(it) }

    private fun on(year: Int, month: Int, day: Int, hour: Int = 12) = LocalDateTime.of(year, month, day, hour, 0)

    /** 2019: December (three photos) and March (one); 2021: May (one); two photos with no date. */
    private fun mixed() = TestLibrary().apply {
        tracked(1, testPath("Pictures"), "My pictures")
        folder(10, testPath("Pictures"))
        folder(11, testPath("Pictures", "Holidays"))
        photo(1, 10, "a.jpg", on(2019, 12, 25))
        photo(2, 11, "b.jpg", on(2019, 12, 31))
        photo(3, 10, "c.jpg", on(2019, 12, 1))
        photo(4, 11, "d.jpg", on(2019, 3, 5))
        photo(5, 10, "e.jpg", on(2021, 5, 5))
        photo(7, 11, "undated b.jpg")
        photo(6, 10, "undated a.jpg")
    }

    @Test
    fun `the top level has a tile for each year with photos, newest first, then the photos with no date`() {
        val level = grouping.topLevel(mixed().snapshot(), ShowBy.DATE_TAKEN)
        assertEquals(listOf("2021", "2019"), level.tiles.map { it.name })
        assertEquals(listOf(1, 4), level.tiles.map { it.photoCount })
        assertEquals(ids(7, 6), level.photos, "by full path: Holidays comes before the file in Pictures itself")
        assertEquals(top, level.key)
        assertEquals(emptyList(), level.path)
    }

    @Test
    fun `a year has a tile for each month with photos, newest first, and no photos of its own`() {
        val level = assertNotNull(grouping.level(mixed().snapshot(), GroupKey.Year(2019)))
        assertEquals(listOf("December", "March"), level.tiles.map { it.name })
        assertEquals(listOf(3, 1), level.tiles.map { it.photoCount })
        assertEquals(listOf(GroupKey.Month(2019, Month.DECEMBER), GroupKey.Month(2019, Month.MARCH)), level.tiles.map { it.key })
        assertEquals(emptyList(), level.photos)
        assertEquals(listOf("2019"), level.path.map { it.name })
    }

    @Test
    fun `a year with one month still shows that month's tile`() {
        val level = assertNotNull(grouping.level(mixed().snapshot(), GroupKey.Year(2021)))
        assertEquals(listOf("May"), level.tiles.map { it.name })
    }

    @Test
    fun `a month shows its photos newest first with its year above it in the path`() {
        val level = assertNotNull(grouping.level(mixed().snapshot(), GroupKey.Month(2019, Month.DECEMBER)))
        assertEquals(ids(2, 1, 3), level.photos)
        assertEquals(emptyList(), level.tiles)
        assertEquals(listOf("2019", "December"), level.path.map { it.name })
        assertEquals(listOf(GroupKey.Year(2019), GroupKey.Month(2019, Month.DECEMBER)), level.path.map { it.key })
    }

    @Test
    fun `month names are in the language of the screens`() {
        val level = assertNotNull(Grouping(Locale.GERMAN).level(mixed().snapshot(), GroupKey.Year(2019)))
        assertEquals(listOf("Dezember", "März"), level.tiles.map { it.name })
    }

    @Test
    fun `photos taken at the same time are in order of their full path`() {
        val library = TestLibrary().apply {
            tracked(1, testPath("P"), "P")
            folder(10, testPath("P")); folder(11, testPath("P", "A")); folder(12, testPath("P", "B"))
            photo(1, 12, "a.jpg", on(2020, 1, 1)); photo(2, 11, "z.jpg", on(2020, 1, 1)); photo(3, 11, "b.jpg", on(2020, 1, 1))
        }
        assertEquals(ids(3, 2, 1), grouping.photoSequence(library.snapshot(), GroupKey.Month(2020, Month.JANUARY)))
    }

    @Test
    fun `the last moment of a year stays in that year`() {
        val library = TestLibrary().apply {
            tracked(1, testPath("P"), "P"); folder(10, testPath("P"))
            photo(1, 10, "a.jpg", LocalDateTime.of(2019, 12, 31, 23, 59, 59))
            photo(2, 10, "b.jpg", LocalDateTime.of(2020, 1, 1, 0, 0, 0))
        }
        val level = grouping.topLevel(library.snapshot(), ShowBy.DATE_TAKEN)
        assertEquals(listOf("2020" to 1, "2019" to 1), level.tiles.map { it.name to it.photoCount })
    }

    @Test
    fun `a year's collage is its four newest photos across its months, and tiles carry no place`() {
        val library = mixed().apply { photo(8, 10, "f.jpg", on(2019, 3, 6)) }
        val tile = grouping.topLevel(library.snapshot(), ShowBy.DATE_TAKEN).tiles.single { it.name == "2019" }
        assertEquals(ids(2, 1, 3, 8), tile.collage)
        assertNull(tile.place)
    }

    @Test
    fun `when no photo has a date there are no tiles, only every photo`() {
        val library = TestLibrary().apply {
            tracked(1, testPath("P"), "P"); folder(10, testPath("P"))
            photo(1, 10, "b.jpg"); photo(2, 10, "a.jpg")
        }
        val level = grouping.topLevel(library.snapshot(), ShowBy.DATE_TAKEN)
        assertEquals(emptyList(), level.tiles)
        assertEquals(ids(2, 1), level.photos)
    }

    @Test
    fun `the photos with no date are stepped through as a set of their own`() {
        assertEquals(ids(7, 6), grouping.photoSequence(mixed().snapshot(), top))
    }

    @Test
    fun `when a month's last photo goes the nearest existing level is its year, then the top level`() {
        val library = mixed()
        val place = listOf(GroupKey.Year(2019), GroupKey.Month(2019, Month.MARCH))
        library.removePhoto(4)
        assertEquals(GroupKey.Year(2019), grouping.nearestExisting(library.snapshot(), place))
        listOf(1L, 2, 3).forEach(library::removePhoto)
        val after = library.snapshot()
        assertNull(grouping.nearestExisting(after, place))
        assertEquals(top, grouping.levelOrNearest(after, ShowBy.DATE_TAKEN, place).key)
    }

    @Test
    fun `an empty library has an empty top level`() {
        val level = grouping.topLevel(TestLibrary().snapshot(), ShowBy.DATE_TAKEN)
        assertEquals(emptyList(), level.tiles)
        assertEquals(emptyList(), level.photos)
    }
}
