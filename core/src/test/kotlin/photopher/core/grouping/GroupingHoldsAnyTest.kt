package photopher.core.grouping

import photopher.core.library.LibrarySnapshot
import photopher.core.library.PhotoSummary
import photopher.core.photo.Camera
import photopher.core.photo.PhotoId
import photopher.core.place.FolderId
import photopher.core.place.UpperCaseUtf16PathKeys
import java.time.LocalDateTime
import java.time.Month
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whether a group holds any of some photos, which may have left the library since. */
class GroupingHoldsAnyTest {
    private val grouping = Grouping(Locale.ENGLISH)

    /** Pictures (10), then Holidays (11), then Beach (12). Only Beach holds a photo, so the three are one chain. */
    private val chain: LibrarySnapshot = TestLibrary().apply {
        tracked(1, testPath("Pictures"), "Pictures")
        folder(10, testPath("Pictures"))
        folder(11, testPath("Pictures", "Holidays"))
        folder(12, testPath("Pictures", "Holidays", "Beach"))
        photo(1, 12, "a.jpg", takenOn(1), Camera("Canon", "EOS"))
    }.snapshot()

    private fun folder(id: Long) = GroupKey.Folder(FolderId(id))

    private fun gone(folder: Long, takenAt: LocalDateTime? = null, camera: Camera = Camera.NOT_RECORDED) =
        PhotoSummary(PhotoId(99), FolderId(folder), "gone.jpg", UpperCaseUtf16PathKeys.keyOf("gone.jpg"), takenAt, camera)

    @Test
    fun `a folder that has become part of a chain is no level but still holds its photos`() {
        assertNull(grouping.level(chain, folder(11)))
        assertTrue(grouping.holdsAny(chain, folder(11), chain.photos.values))
    }

    @Test
    fun `a folder holds the photos of every folder below it, not those above it`() {
        assertTrue(grouping.holdsAny(chain, folder(10), listOf(gone(12))))
        assertTrue(grouping.holdsAny(chain, folder(12), listOf(gone(12))))
        assertFalse(grouping.holdsAny(chain, folder(12), listOf(gone(11))))
    }

    @Test
    fun `a photo of a folder no longer used is in no folder group`() {
        assertFalse(grouping.holdsAny(chain.copy(trackedFolders = emptyList()), folder(12), listOf(gone(12))))
        assertFalse(grouping.holdsAny(chain.copy(folders = emptyMap()), folder(12), listOf(gone(12))))
    }

    @Test
    fun `a photo is in the groups of its own year, month, make and model`() {
        val photo = listOf(gone(12, takenOn(3), Camera("Canon", "EOS")))
        for (key in listOf(GroupKey.Year(2021), GroupKey.Month(2021, Month.MAY), GroupKey.CameraMake("Canon"), GroupKey.CameraModel("Canon", "EOS"))) {
            assertTrue(grouping.holdsAny(chain, key, photo), "$key")
        }
        for (key in listOf(GroupKey.Year(2020), GroupKey.Month(2021, Month.JUNE), GroupKey.CameraMake("Apple"), GroupKey.CameraModel("Canon", "EOS 5"))) {
            assertFalse(grouping.holdsAny(chain, key, photo), "$key")
        }
    }

    @Test
    fun `no group holds any of no photos`() {
        assertFalse(grouping.holdsAny(chain, folder(12), emptyList()))
    }
}
