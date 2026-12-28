package photopher.core.grouping

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import photopher.core.library.LibrarySnapshot
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.assertEquals

/** However her photos are shown, going into every tile reaches each of them once and only once. */
class GroupingEveryPhotoOnceTest {
    private val grouping = Grouping(Locale.ENGLISH)

    /** Nested and overlapping tracked folders, two drives, a chain, and photos with every mix of details missing. */
    private fun mixedLibrary(): LibrarySnapshot = TestLibrary().apply {
        tracked(1, testPath("Pictures"), "Pictures")
        tracked(2, testPath("Pictures", "Holidays"), "Holiday snaps", reachedByOuter = true)
        tracked(3, testPath("Pictures", "Private", "Wedding"), "Wedding", reachedByOuter = false)
        tracked(4, testPath("Backup"), "Backup", testDriveB)
        folder(10, testPath("Pictures"))
        folder(11, testPath("Pictures", "Holidays"))
        folder(12, testPath("Pictures", "Holidays", "2019"))
        folder(13, testPath("Pictures", "Private", "Wedding"))
        folder(20, testPath("Backup"), testDriveB)
        folder(21, testPath("Backup", "DCIM"), testDriveB)
        folder(22, testPath("Backup", "DCIM", "Camera"), testDriveB)
        val folders = listOf(10L, 11L, 12L, 13L, 22L)
        val cameras = listOf(
            Camera("Canon", "EOS"), Camera("Canon", null), Camera(null, "EOS"), Camera.NOT_RECORDED, Camera("Apple", "iPhone 12"),
            Camera("APPLE", "iPhone 12"), Camera("Canon", "PowerShot"),
        )
        for (id in 1L..210L) {
            // A date missing from every fourth photo; the others spread over three years. The three steps differ so
            // that every camera meets every folder, with and without a date.
            val takenAt = if (id % 4 == 0L) null else LocalDateTime.of(2018 + (id % 3).toInt(), 1 + (id % 12).toInt(), 1, 0, 0)
            photo(id, folders[(id % 5).toInt()], "p$id.jpg", takenAt, cameras[(id % 7).toInt()])
        }
    }.snapshot()

    private fun reachedFrom(snapshot: LibrarySnapshot, level: GroupLevel): List<PhotoId> {
        val below = level.tiles.flatMap { tile ->
            val inside = checkNotNull(grouping.level(snapshot, tile.key)) { "${tile.name} opens no level" }
            reachedFrom(snapshot, inside).also { assertEquals(it.size, tile.photoCount, "the count on ${tile.name}") }
        }
        return below + level.photos
    }

    @ParameterizedTest
    @EnumSource(ShowBy::class)
    fun `every photo is reached exactly once, and the counts and loose photos add up`(showBy: ShowBy) {
        val snapshot = mixedLibrary()
        val top = grouping.topLevel(snapshot, showBy)
        assertEquals(snapshot.photos.keys.sortedBy { it.value }, reachedFrom(snapshot, top).sortedBy { it.value })
        assertEquals(snapshot.photos.size, top.tiles.sumOf { it.photoCount } + top.photos.size)
    }
}
