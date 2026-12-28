package photopher.core.grouping

import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GroupingCameraLevelsTest {
    private val grouping = Grouping(Locale.ENGLISH)
    private val top = GroupKey.Top(ShowBy.CAMERA)
    private val canon = GroupKey.CameraMake("Canon")

    private fun ids(vararg values: Long) = values.map { PhotoId(it) }

    /**
     * Canon: EOS 450D (two photos), EOS 5D (one) and two photos with no model; Apple: iPhone 12 (one); and two with
     * no make, one of which has a model.
     */
    private fun mixed() = TestLibrary().apply {
        tracked(1, testPath("Pictures"), "My pictures")
        folder(10, testPath("Pictures"))
        photo(1, 10, "a.jpg", takenOn(1), Camera("Canon", "Canon EOS 450D"))
        photo(2, 10, "b.jpg", takenOn(2), Camera("Canon", "Canon EOS 450D"))
        photo(3, 10, "c.jpg", takenOn(3), Camera("Canon", "Canon EOS 5D"))
        photo(4, 10, "d.jpg", takenOn(4), Camera("Canon", null))
        photo(5, 10, "e.jpg", takenOn(5), Camera("Canon", null))
        photo(6, 10, "f.jpg", takenOn(6), Camera("Apple", "iPhone 12"))
        photo(7, 10, "g.jpg", takenOn(7), Camera(null, "Mystery 3000"))
        photo(8, 10, "h.jpg", takenOn(8))
    }

    @Test
    fun `the top level has a tile for each make, A to Z, then the photos with no make even when a model is recorded`() {
        val level = grouping.topLevel(mixed().snapshot(), ShowBy.CAMERA)
        assertEquals(listOf("Apple" to 1, "Canon" to 5), level.tiles.map { it.name to it.photoCount })
        assertEquals(ids(8, 7), level.photos)
        assertEquals(top, level.key)
    }

    @Test
    fun `a make has a tile for each model, numbers by value, then its photos with no model`() {
        val level = assertNotNull(grouping.level(mixed().snapshot(), canon))
        assertEquals(listOf("Canon EOS 5D" to 1, "Canon EOS 450D" to 2), level.tiles.map { it.name to it.photoCount })
        assertEquals(ids(5, 4), level.photos)
        assertEquals(listOf("Canon"), level.path.map { it.name })
        assertNull(level.place)
    }

    @Test
    fun `a model shows its photos, named as recorded, under its make`() {
        val key = GroupKey.CameraModel("Apple", "iPhone 12")
        val level = assertNotNull(grouping.level(mixed().snapshot(), key))
        assertEquals(ids(6), level.photos)
        assertEquals(emptyList(), level.tiles)
        assertEquals(listOf(PathPart("Apple", GroupKey.CameraMake("Apple")), PathPart("iPhone 12", key)), level.path)
    }

    @Test
    fun `the same model name under two makes is two groups`() {
        val library = TestLibrary().apply {
            tracked(1, testPath("P"), "P"); folder(10, testPath("P"))
            photo(1, 10, "a.jpg", null, Camera("One", "X100")); photo(2, 10, "b.jpg", null, Camera("Two", "X100"))
        }
        assertEquals(ids(2), grouping.photoSequence(library.snapshot(), GroupKey.CameraModel("Two", "X100")))
    }

    @Test
    fun `makes that differ only in capitals are groups of their own, side by side`() {
        val library = TestLibrary().apply {
            tracked(1, testPath("P"), "P"); folder(10, testPath("P"))
            photo(1, 10, "a.jpg", null, Camera("samsung", "S9")); photo(2, 10, "b.jpg", null, Camera("Sony", "A7"))
            photo(3, 10, "c.jpg", null, Camera("SAMSUNG", "S8"))
        }
        assertEquals(listOf("SAMSUNG", "samsung", "Sony"), grouping.topLevel(library.snapshot(), ShowBy.CAMERA).tiles.map { it.name })
    }

    @Test
    fun `a make's collage is its four newest photos, those with no model included`() {
        val tile = grouping.topLevel(mixed().snapshot(), ShowBy.CAMERA).tiles.single { it.name == "Canon" }
        assertEquals(ids(5, 4, 3, 2), tile.collage)
        assertNull(tile.place)
    }

    @Test
    fun `when no photo has a make there are no tiles, only every photo`() {
        val library = TestLibrary().apply {
            tracked(1, testPath("P"), "P"); folder(10, testPath("P")); photo(1, 10, "a.jpg"); photo(2, 10, "b.jpg")
        }
        val level = grouping.topLevel(library.snapshot(), ShowBy.CAMERA)
        assertEquals(emptyList(), level.tiles)
        assertEquals(ids(1, 2), level.photos)
    }

    @Test
    fun `each kind of loose photo is stepped through as a set of its own`() {
        val snapshot = mixed().snapshot()
        assertEquals(ids(8, 7), grouping.photoSequence(snapshot, top))
        assertEquals(ids(5, 4), grouping.photoSequence(snapshot, canon))
    }

    @Test
    fun `a make or model with no photos is not a level`() {
        val snapshot = mixed().snapshot()
        assertNull(grouping.level(snapshot, GroupKey.CameraMake("Nikon")))
        assertNull(grouping.level(snapshot, GroupKey.CameraModel("Canon", "iPhone 12")))
        assertEquals(canon, grouping.nearestExisting(snapshot, listOf(canon, GroupKey.CameraModel("Canon", "gone"))))
    }
}
