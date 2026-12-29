package photopher.core.grouping

import photopher.core.photo.PhotoId
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GroupingAllPhotosTest {
    private val grouping = Grouping(Locale.ENGLISH)
    private val top = GroupKey.Top(ShowBy.ALL_PHOTOS)

    private fun ids(vararg values: Long) = values.map { PhotoId(it) }

    private fun on(year: Int, month: Int, day: Int) = LocalDateTime.of(year, month, day, 12, 0)

    /** December 2019 (two photos, in two folders), December 2018 (one), March 2019 (one) and two photos with no date. */
    private fun mixed() = TestLibrary().apply {
        tracked(1, testPath("Pictures"), "My pictures")
        folder(10, testPath("Pictures"))
        folder(11, testPath("Pictures", "Holidays"))
        photo(1, 10, "a.jpg", on(2019, 12, 25))
        photo(2, 11, "b.jpg", on(2019, 12, 31))
        photo(3, 10, "c.jpg", on(2018, 12, 1))
        photo(4, 11, "d.jpg", on(2019, 3, 5))
        photo(7, 11, "undated b.jpg")
        photo(6, 10, "undated a.jpg")
    }

    @Test
    fun `the list holds every photo once, newest first and the undated ones last, with no groups and no path`() {
        val level = grouping.topLevel(mixed().snapshot(), ShowBy.ALL_PHOTOS)
        assertEquals(ids(2, 1, 4, 3, 7, 6), level.photos)
        assertEquals(top, level.key)
        assertTrue(level.tiles.isEmpty() && level.path.isEmpty() && level.place == null)
    }

    @Test
    fun `each month with photos has one heading at its first photo, and the same month of two years has two`() {
        val level = grouping.topLevel(mixed().snapshot(), ShowBy.ALL_PHOTOS)
        val expected = listOf(
            MonthHeading(0, YearMonth.of(2019, 12)), MonthHeading(2, YearMonth.of(2019, 3)),
            MonthHeading(3, YearMonth.of(2018, 12)), MonthHeading(4, null),
        )
        assertEquals(expected, level.headings)
    }

    @Test
    fun `with every date known there is no heading for undated photos`() {
        val library = mixed().apply { removePhoto(6); removePhoto(7) }
        assertTrue(grouping.topLevel(library.snapshot(), ShowBy.ALL_PHOTOS).headings.none { it.month == null })
    }

    @Test
    fun `with no date known the heading for undated photos is the only one`() {
        val library = mixed().apply { (1L..4L).forEach(::removePhoto) }
        assertEquals(listOf(MonthHeading(0, null)), grouping.topLevel(library.snapshot(), ShowBy.ALL_PHOTOS).headings)
    }

    @Test
    fun `a month's heading goes with its only photo`() {
        val library = mixed().apply { removePhoto(4) }
        val months = grouping.topLevel(library.snapshot(), ShowBy.ALL_PHOTOS).headings.map { it.month }
        assertEquals(listOf(YearMonth.of(2019, 12), YearMonth.of(2018, 12), null), months)
    }

    @Test
    fun `an empty library has an empty list with no headings`() {
        val level = grouping.topLevel(TestLibrary().snapshot(), ShowBy.ALL_PHOTOS)
        assertTrue(level.photos.isEmpty() && level.headings.isEmpty())
    }

    @Test
    fun `a photo opened from the list steps through every photo`() {
        assertEquals(ids(2, 1, 4, 3, 7, 6), grouping.photoSequence(mixed().snapshot(), top))
    }

    @Test
    fun `no other way of showing has headings among its photos`() {
        val snapshot = mixed().snapshot()
        for (showBy in ShowBy.entries - ShowBy.ALL_PHOTOS) assertTrue(grouping.topLevel(snapshot, showBy).headings.isEmpty(), "$showBy")
    }
}
