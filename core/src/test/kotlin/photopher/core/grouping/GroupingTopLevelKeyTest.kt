package photopher.core.grouping

import photopher.core.place.FolderId
import photopher.core.place.TrackedFolderId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GroupingTopLevelKeyTest {
    private val grouping = Grouping(NameOrder.forLocale(Locale.ENGLISH))

    @Test
    fun `a top-level tracked folder's key is the folder its tile opens`() {
        val lib = TestLibrary()
        lib.tracked(1, testPath("lib", "Holidays"), "Holidays")
        lib.folder(10, testPath("lib", "Holidays"))
        lib.photo(100, 10, "a.jpg")
        assertEquals(GroupKey.Folder(FolderId(10)), grouping.topLevelKeyOf(lib.snapshot(), TrackedFolderId(1)))
    }

    @Test
    fun `a combined chain at the top level gives the key of the chain's last folder`() {
        val lib = TestLibrary()
        lib.tracked(1, testPath("lib", "Phone backup"), "Phone backup")
        lib.folder(10, testPath("lib", "Phone backup"))
        lib.folder(11, testPath("lib", "Phone backup", "DCIM"))
        lib.folder(12, testPath("lib", "Phone backup", "DCIM", "Camera"))
        lib.photo(100, 12, "a.jpg")
        assertEquals(GroupKey.Folder(FolderId(12)), grouping.topLevelKeyOf(lib.snapshot(), TrackedFolderId(1)))
    }

    @Test
    fun `a tracked folder reached by an outer one's walk has no top-level key`() {
        val lib = TestLibrary()
        lib.tracked(1, testPath("lib", "Pictures"), "Pictures")
        lib.tracked(2, testPath("lib", "Pictures", "Holidays"), "Holidays", reachedByOuter = true)
        lib.folder(10, testPath("lib", "Pictures"))
        lib.folder(11, testPath("lib", "Pictures", "Holidays"))
        lib.photo(100, 11, "a.jpg")
        assertNull(grouping.topLevelKeyOf(lib.snapshot(), TrackedFolderId(2)))
    }

    @Test
    fun `a tracked folder with no photos has no top-level key`() {
        val lib = TestLibrary()
        lib.tracked(1, testPath("lib", "Empty"), "Empty")
        lib.folder(10, testPath("lib", "Empty"))
        assertNull(grouping.topLevelKeyOf(lib.snapshot(), TrackedFolderId(1)))
    }

    @Test
    fun `an unknown tracked folder has no top-level key`() {
        val lib = TestLibrary()
        lib.tracked(1, testPath("lib", "Holidays"), "Holidays")
        lib.folder(10, testPath("lib", "Holidays"))
        lib.photo(100, 10, "a.jpg")
        assertNull(grouping.topLevelKeyOf(lib.snapshot(), TrackedFolderId(9)))
    }
}
