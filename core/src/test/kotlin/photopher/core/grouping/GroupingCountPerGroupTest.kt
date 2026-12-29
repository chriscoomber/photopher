package photopher.core.grouping

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How many of some photos each group holds, whichever level it is on. */
class GroupingCountPerGroupTest {
    private val grouping = Grouping(Locale.ENGLISH)

    /**
     * A chain (Pictures, then Old), a folder with photos and sub-folders, and a tracked folder of its own (Wedding) whose folder
     * row is linked in under Pictures through a hidden one.
     */
    private val snapshot: LibrarySnapshot = TestLibrary().apply {
        tracked(1, testPath("Pictures"), "Pictures")
        tracked(2, testPath("Pictures", "Old", "Private", "Wedding"), "Wedding", reachedByOuter = false)
        folder(10, testPath("Pictures"))
        folder(11, testPath("Pictures", "Old"))
        folder(12, testPath("Pictures", "Old", "Beach"))
        folder(13, testPath("Pictures", "Old", "Beach", "Boat"))
        folder(14, testPath("Pictures", "Old", "Private"))
        folder(15, testPath("Pictures", "Old", "Private", "Wedding"))
        val folders = listOf(11L, 12L, 13L, 15L)
        val cameras = listOf(Camera("Canon", "EOS"), Camera("Canon", null), Camera(null, "EOS"), Camera.NOT_RECORDED, Camera("Apple", "iPhone 12"))
        for (id in 1L..80L) {
            photo(id, folders[(id % 4).toInt()], "p$id.jpg", if (id % 3 == 0L) null else takenOn(1 + (id % 28).toInt()), cameras[(id % 5).toInt()])
        }
    }.snapshot()

    private fun ids(ids: Iterable<Long>) = ids.map(::PhotoId).toSet()

    /** Goes into every tile under [level], checking its count of [some], and gives the photos there. */
    private fun check(level: GroupLevel, some: Set<PhotoId>, counts: Map<GroupKey, Int>): List<PhotoId> = level.photos + level.tiles.flatMap { tile ->
        check(checkNotNull(grouping.level(snapshot, tile.key)), some, counts).also { inside ->
            assertEquals(inside.count(some::contains), counts[tile.key] ?: 0, "the count of ${tile.name}")
        }
    }

    @ParameterizedTest
    @EnumSource(ShowBy::class)
    fun `every group at every level counts those in it, sub-groups included`(showBy: ShowBy) {
        for (some in listOf(ids(listOf(7L)), ids((1L..80L).filter { it % 7 < 3 }), ids(1L..80L))) {
            check(grouping.topLevel(snapshot, showBy), some, grouping.countPerGroup(snapshot, some))
        }
    }

    @Test
    fun `a group that holds none of them is left out, and no photos give no counts`() {
        assertEquals(emptyMap(), grouping.countPerGroup(snapshot, emptySet()))
        assertTrue(grouping.countPerGroup(snapshot, ids(listOf(7L))).values.all { it == 1 })
    }

    @Test
    fun `a photo that is not in the library counts nowhere`() {
        assertEquals(emptyMap(), grouping.countPerGroup(snapshot, ids(listOf(999L))))
    }
}
